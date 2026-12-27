package br.com.carolmoda.vendas.service;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.caixa.dto.FormaDePagamento;
import br.com.carolmoda.crediario.dto.ClienteResumo;
import br.com.carolmoda.crediario.dto.ContaResumo;
import br.com.carolmoda.crediario.service.ClienteService;
import br.com.carolmoda.crediario.service.CrediarioService;
import br.com.carolmoda.infra.dto.DadosDaLoja;
import br.com.carolmoda.infra.service.ConfiguracaoService;
import br.com.carolmoda.seguranca.service.UsuarioService;
import br.com.carolmoda.shared.util.Datas;
import br.com.carolmoda.shared.util.Dinheiro;
import br.com.carolmoda.shared.util.WhatsApp;
import br.com.carolmoda.vendas.dto.ComprovanteDeVenda;
import br.com.carolmoda.vendas.dto.DevolucaoResumo;
import br.com.carolmoda.vendas.dto.PagamentoResumo;
import br.com.carolmoda.vendas.dto.ParcelaDoComprovante;
import br.com.carolmoda.vendas.dto.ResumoDeVendas;
import br.com.carolmoda.vendas.dto.TotalDoDia;
import br.com.carolmoda.vendas.dto.TotalPorFormaDeVenda;
import br.com.carolmoda.vendas.dto.TotalPorUsuaria;
import br.com.carolmoda.vendas.dto.VendaResumo;
import br.com.carolmoda.vendas.dto.VendasDoDia;
import br.com.carolmoda.vendas.model.Devolucao;
import br.com.carolmoda.vendas.model.Venda;
import br.com.carolmoda.vendas.repository.DevolucaoRepository;
import br.com.carolmoda.vendas.repository.VendaRepository;
import lombok.RequiredArgsConstructor;

/**
 * Telas de leitura das vendas: vendas do dia e do período, uma venda, o comprovante e os totais do dashboard e dos
 * relatórios. Só leitura: lê os repositórios de vendas direto e pede ao dono os dados de outro domínio (conta do
 * crediário, cliente, loja, usuária), sempre em lote. Nunca grava.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ConsultaDeVendas {

	private final VendaRepository vendas;
	private final DevolucaoRepository devolucoes;
	private final VendaService vendaService;
	private final CrediarioService crediario;
	private final ClienteService clientes;
	private final ConfiguracaoService configuracoes;
	private final UsuarioService usuarios;

	public VendaResumo obter(Long id) {
		return resumo(vendaService.buscar(id));
	}

	/** Vendas de um período (os dois dias incluídos), da mais recente para a mais antiga, canceladas inclusive. */
	public List<VendaResumo> doPeriodo(LocalDate de, LocalDate ate) {
		return resumos(vendas.findByRegistradaEmGreaterThanEqualAndRegistradaEmLessThanOrderByRegistradaEmDescIdDesc(
				de.atStartOfDay(), ate.plusDays(1).atStartOfDay()));
	}

	public VendasDoDia doDia(LocalDate data) {
		List<VendaResumo> lista = doPeriodo(data, data);
		List<VendaResumo> concluidas = lista.stream().filter(v -> v.canceladaEm() == null).toList();
		return new VendasDoDia(data, concluidas.size(),
				Dinheiro.somar(concluidas.stream().map(VendaResumo::valorTotal).toList()), lista);
	}

	/** Resumo de uma venda, com a conta do crediário e as devoluções. */
	public VendaResumo resumo(Venda venda) {
		return resumos(List.of(venda)).getFirst();
	}

	/** Venda acabada de registrar: ainda não tem devolução, e a conta do crediário veio de quem abriu. */
	public static VendaResumo resumoDaNova(Venda venda, ContaResumo conta) {
		return resumo(venda, conta, List.of());
	}

	/**
	 * Resumo de várias vendas com um número fixo de consultas, qualquer que seja a quantidade: devoluções e contas do
	 * crediário vêm numa consulta cada, e os pagamentos em lote (coleção LAZY com {@code default_batch_fetch_size}).
	 */
	private List<VendaResumo> resumos(List<Venda> lista) {
		if (lista.isEmpty()) {
			return List.of();
		}
		List<Long> ids = lista.stream().map(Venda::getId).toList();
		Map<Long, List<DevolucaoResumo>> devolvidas = devolucoes.findByVendaIdIn(ids).stream()
				.sorted(Comparator.comparing(Devolucao::getRegistradaEm).thenComparing(Devolucao::getId))
				.collect(Collectors.groupingBy(Devolucao::getVendaId,
						Collectors.mapping(d -> VendaService.resumo(d, null), Collectors.toList())));
		List<Long> noCrediario = lista.stream().filter(v -> v.valorNoCrediario().signum() > 0).map(Venda::getId).toList();
		Map<Long, ContaResumo> contas = crediario.contasDasVendas(noCrediario);
		return lista.stream()
				.map(v -> resumo(v, contas.get(v.getId()), devolvidas.getOrDefault(v.getId(), List.of())))
				.toList();
	}

	private static VendaResumo resumo(Venda v, ContaResumo conta, List<DevolucaoResumo> devolvidas) {
		List<PagamentoResumo> pagamentos = v.getPagamentos().stream()
				.map(p -> new PagamentoResumo(p.getForma(), p.getForma().destino(), p.getValor(), p.getParcelasCartao()))
				.toList();
		return new VendaResumo(v.getId(), v.getSessaoCaixaId(), v.getRegistradaEm(), v.getRegistradaPor(),
				v.getValorTotal(), v.getDescricao(), v.getClienteId(), pagamentos, v.getDinheiroRecebido(), v.getTroco(),
				v.getSituacao().name(), v.getCanceladaEm(), v.getCanceladaPor(), v.getMotivoCancelamento(), conta,
				Dinheiro.somar(devolvidas.stream().map(DevolucaoResumo::valor).toList()), devolvidas);
	}

	/** Comprovante não fiscal para imprimir ou mandar pelo WhatsApp (RF16). Pode ser reimpresso a qualquer hora. */
	public ComprovanteDeVenda comprovante(Long id) {
		Venda venda = vendaService.buscar(id);
		VendaResumo resumo = resumo(venda);
		DadosDaLoja loja = configuracoes.dadosDaLoja();
		ClienteResumo cliente = venda.getClienteId() == null ? null : clientes.obter(venda.getClienteId());
		List<ParcelaDoComprovante> parcelas = resumo.crediario() == null ? List.of()
				: resumo.crediario().parcelas().stream()
						.map(p -> new ParcelaDoComprovante(p.numero(), resumo.crediario().parcelas().size(), p.vencimento(),
								p.valor()))
						.toList();
		String texto = textoDoComprovante(loja, resumo, parcelas);
		return new ComprovanteDeVenda(loja, venda.getId(), venda.getRegistradaEm(), usuarios.nome(venda.getRegistradaPor()),
				cliente == null ? null : cliente.nome(), venda.getDescricao(), venda.getValorTotal(), resumo.pagamentos(),
				venda.getDinheiroRecebido(), venda.getTroco(), parcelas, venda.estaCancelada(), texto,
				cliente == null ? null : WhatsApp.link(cliente.telefone(), texto));
	}

	private static String textoDoComprovante(DadosDaLoja loja, VendaResumo venda, List<ParcelaDoComprovante> parcelas) {
		StringBuilder t = new StringBuilder();
		t.append('*').append(loja.nomeDaLoja()).append("* · comprovante da compra de ")
				.append(Datas.formatar(venda.registradaEm())).append('\n');
		if (venda.canceladaEm() != null) {
			t.append("VENDA CANCELADA\n");
		}
		if (venda.descricao() != null) {
			t.append(venda.descricao()).append('\n');
		}
		t.append("Total: ").append(Dinheiro.formatar(venda.valorTotal())).append('\n');
		for (PagamentoResumo p : venda.pagamentos()) {
			t.append(p.forma().descricao());
			if (p.parcelasNoCartao() != null && p.parcelasNoCartao() > 1) {
				t.append(" em ").append(p.parcelasNoCartao()).append('x');
			}
			t.append(": ").append(Dinheiro.formatar(p.valor()));
			if (p.forma() == FormaDePagamento.DINHEIRO && venda.troco().signum() > 0) {
				t.append(" (troco ").append(Dinheiro.formatar(venda.troco())).append(')');
			}
			t.append('\n');
		}
		if (!parcelas.isEmpty()) {
			t.append("Parcelas do crediário:\n");
			parcelas.forEach(p -> t.append(p.numero()).append('/').append(p.totalDeParcelas()).append(" vence ")
					.append(Datas.formatar(p.vencimento())).append(": ").append(Dinheiro.formatar(p.valor())).append('\n'));
		}
		if (loja.rodapeDoComprovante() != null) {
			t.append(loja.rodapeDoComprovante()).append('\n');
		}
		t.append("Não é documento fiscal.");
		return t.toString();
	}

	/** Cada devolução feita no período, pela data da devolução (movimento e exportação). */
	public List<DevolucaoResumo> devolucoesDoPeriodo(LocalDate de, LocalDate ate) {
		return devolucoes.findByRegistradaEmGreaterThanEqualAndRegistradaEmLessThanOrderByRegistradaEmAscIdAsc(
				de.atStartOfDay(), ate.plusDays(1).atStartOfDay()).stream().map(d -> VendaService.resumo(d, null)).toList();
	}

	/** Só os dias que tiveram venda, em ordem. */
	public List<TotalDoDia> porDia(LocalDate de, LocalDate ate) {
		return vendas.totaisPorDia(de.atStartOfDay(), ate.plusDays(1).atStartOfDay()).stream()
				.map(d -> new TotalDoDia(d.getData(), d.getQuantidade(), Dinheiro.normalizar(d.getTotal()))).toList();
	}

	public List<TotalPorFormaDeVenda> porForma(LocalDate de, LocalDate ate) {
		return vendas.totaisPorForma(de.atStartOfDay(), ate.plusDays(1).atStartOfDay()).stream()
				.map(f -> new TotalPorFormaDeVenda(FormaDePagamento.valueOf(f.getForma()), f.getQuantidade(),
						Dinheiro.normalizar(f.getValor())))
				.toList();
	}

	public List<TotalPorUsuaria> porUsuaria(LocalDate de, LocalDate ate) {
		return vendas.totaisPorUsuaria(de.atStartOfDay(), ate.plusDays(1).atStartOfDay()).stream()
				.map(u -> new TotalPorUsuaria(u.getUsuaria(), u.getQuantidade(), Dinheiro.normalizar(u.getTotal()))).toList();
	}

	public ResumoDeVendas resumo(LocalDate de, LocalDate ate) {
		long quantidade = 0;
		long canceladas = 0;
		var total = Dinheiro.ZERO;
		var cancelado = Dinheiro.ZERO;
		for (VendaRepository.PorSituacao s : vendas.totaisPorSituacao(de.atStartOfDay(), ate.plusDays(1).atStartOfDay())) {
			if ("CONCLUIDA".equals(s.getSituacao())) {
				quantidade = s.getQuantidade();
				total = Dinheiro.normalizar(s.getTotal());
			}
			else {
				canceladas = s.getQuantidade();
				cancelado = Dinheiro.normalizar(s.getTotal());
			}
		}
		return new ResumoDeVendas(quantidade, total, canceladas, cancelado);
	}

}
