package br.com.carolmoda.vendas.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.caixa.dto.FormaDePagamento;
import br.com.carolmoda.caixa.service.CaixaService;
import br.com.carolmoda.crediario.dto.ClienteResumo;
import br.com.carolmoda.crediario.dto.ContaResumo;
import br.com.carolmoda.crediario.service.ClienteService;
import br.com.carolmoda.crediario.service.CrediarioService;
import br.com.carolmoda.crediario.service.CreditoService;
import br.com.carolmoda.infra.dto.DadosDaLoja;
import br.com.carolmoda.infra.service.ConfiguracaoService;
import br.com.carolmoda.seguranca.service.UsuarioAtual;
import br.com.carolmoda.seguranca.service.UsuarioService;
import br.com.carolmoda.shared.exception.RecursoNaoEncontradoException;
import br.com.carolmoda.shared.exception.RegraDeNegocioException;
import br.com.carolmoda.shared.util.Datas;
import br.com.carolmoda.shared.util.Dinheiro;
import br.com.carolmoda.shared.util.Texto;
import br.com.carolmoda.shared.util.WhatsApp;
import br.com.carolmoda.vendas.dto.ComprovanteDeVenda;
import br.com.carolmoda.vendas.dto.DestinoDaDevolucao;
import br.com.carolmoda.vendas.dto.DevolucaoResumo;
import br.com.carolmoda.vendas.dto.NovaDevolucao;
import br.com.carolmoda.vendas.dto.NovaVenda;
import br.com.carolmoda.vendas.dto.PagamentoResumo;
import br.com.carolmoda.vendas.dto.ParcelaDoComprovante;
import br.com.carolmoda.vendas.dto.VendaResumo;
import br.com.carolmoda.vendas.dto.VendasDoDia;
import br.com.carolmoda.vendas.model.Devolucao;
import br.com.carolmoda.vendas.model.Pagamento;
import br.com.carolmoda.vendas.model.Venda;
import br.com.carolmoda.vendas.repository.DevolucaoRepository;
import br.com.carolmoda.vendas.repository.VendaRepository;
import lombok.RequiredArgsConstructor;

/**
 * Lançamento e cancelamento de vendas sem itens (RF11–RF14, fase 1), inclusive no crediário (RF18).
 */
@Service
@Transactional
@RequiredArgsConstructor
public class VendaService {

	private final VendaRepository vendas;
	private final CaixaService caixa;
	private final CrediarioService crediario;
	private final UsuarioAtual usuarioAtual;
	private final UsuarioService usuarios;
	private final ClienteService clientes;
	private final ConfiguracaoService configuracoes;
	private final DevolucaoRepository devolucoes;
	private final CreditoService creditos;

	/**
	 * Registra a venda. Se parte dela for no crediário, abre a conta com as parcelas na mesma transação:
	 * ou as duas são gravadas, ou nenhuma. Todas as regras são conferidas antes de gravar.
	 */
	public VendaResumo registrar(NovaVenda nova) {
		Long sessaoId = caixa.exigirSessaoAberta();
		List<Pagamento> pagamentos = nova.pagamentos().stream()
				.map(p -> new Pagamento(p.forma(), Dinheiro.normalizar(p.valor()), p.parcelasNoCartao()))
				.toList();
		if (nova.clienteId() != null) {
			crediario.exigirClienteAtiva(nova.clienteId());
		}
		Venda venda = new Venda(sessaoId, Dinheiro.normalizar(nova.valorTotal()), Texto.vazioComoNulo(nova.descricao()),
				nova.clienteId(), pagamentos, Dinheiro.normalizar(nova.dinheiroRecebido()), usuarioAtual.obter().id());

		BigDecimal aPrazo = venda.valorNoCrediario();
		if (aPrazo.signum() > 0 && nova.crediario() == null) {
			throw new RegraDeNegocioException("Informe em quantas parcelas fica a parte do crediário.");
		}
		if (aPrazo.signum() == 0 && nova.crediario() != null) {
			throw new RegraDeNegocioException("Parcelas só valem quando parte da venda é paga no crediário.");
		}
		if (aPrazo.signum() > 0) {
			crediario.conferirPrazos(aPrazo, nova.crediario());
		}
		BigDecimal comCredito = venda.valorEmCreditoDaCliente();
		if (comCredito.signum() > 0) {
			creditos.conferirSaldo(venda.getClienteId(), comCredito);
		}

		vendas.save(venda);
		if (comCredito.signum() > 0) {
			creditos.usarEmVenda(venda.getClienteId(), venda.getId(), comCredito);
		}
		ContaResumo conta = aPrazo.signum() > 0
				? crediario.abrirConta(venda.getClienteId(), venda.getId(), aPrazo, nova.crediario())
				: null;
		return resumo(venda, conta);
	}

	@Transactional(readOnly = true)
	public VendaResumo obter(Long id) {
		return resumo(buscar(id));
	}

	private VendaResumo resumo(Venda venda) {
		return resumos(List.of(venda)).getFirst();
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
				.collect(Collectors.groupingBy(Devolucao::getVendaId, Collectors.mapping(d -> resumo(d, null), Collectors.toList())));
		List<Long> noCrediario = lista.stream().filter(v -> v.valorNoCrediario().signum() > 0).map(Venda::getId).toList();
		Map<Long, ContaResumo> contas = crediario.contasDasVendas(noCrediario);
		return lista.stream()
				.map(v -> resumo(v, contas.get(v.getId()), devolvidas.getOrDefault(v.getId(), List.of())))
				.toList();
	}

	/** Vendas de um período (os dois dias incluídos), da mais recente para a mais antiga, canceladas inclusive. */
	@Transactional(readOnly = true)
	public List<VendaResumo> doPeriodo(LocalDate de, LocalDate ate) {
		return resumos(vendas.findByRegistradaEmGreaterThanEqualAndRegistradaEmLessThanOrderByRegistradaEmDescIdDesc(
				de.atStartOfDay(), ate.plusDays(1).atStartOfDay()));
	}

	@Transactional(readOnly = true)
	public VendasDoDia doDia(LocalDate data) {
		List<VendaResumo> lista = doPeriodo(data, data);
		List<VendaResumo> concluidas = lista.stream().filter(v -> v.canceladaEm() == null).toList();
		return new VendasDoDia(data, concluidas.size(),
				Dinheiro.somar(concluidas.stream().map(VendaResumo::valorTotal).toList()), lista);
	}

	/**
	 * Cancela uma venda lançada errada. Só vale para vendas do caixa ainda aberto: depois do fechamento
	 * o dia não muda mais (RN10), e a correção passa a ser uma devolução.
	 */
	public VendaResumo cancelar(Long id, String motivo) {
		Venda venda = buscar(id);
		if (venda.estaCancelada()) {
			throw new RegraDeNegocioException("Esta venda já foi cancelada.");
		}
		if (!devolucoes.findByVendaIdOrderByRegistradaEmAscIdAsc(id).isEmpty()) {
			throw new RegraDeNegocioException("Esta venda já tem devolução e não pode mais ser cancelada.");
		}
		if (!caixa.estaAberta(venda.getSessaoCaixaId())) {
			throw new RegraDeNegocioException(
					"Esta venda é de um caixa já fechado e não pode mais ser cancelada. Faça uma devolução.");
		}
		Long sessaoId = caixa.exigirSessaoAberta();
		BigDecimal aDevolver = venda.valorEmDinheiro();
		BigDecimal naGaveta = caixa.dinheiroEsperadoNaGaveta(sessaoId);
		if (aDevolver.compareTo(naGaveta) > 0) {
			throw new RegraDeNegocioException(("Não há dinheiro suficiente na gaveta para devolver %s (esperado na gaveta: %s). "
					+ "Registre um suprimento antes de cancelar.").formatted(Dinheiro.formatar(aDevolver),
							Dinheiro.formatar(naGaveta)));
		}
		if (venda.valorNoCrediario().signum() > 0) {
			crediario.cancelarContaDaVenda(venda.getId());
		}
		if (venda.valorEmCreditoDaCliente().signum() > 0) {
			creditos.devolverDaVendaCancelada(venda.getId());
		}
		venda.cancelar(usuarioAtual.obter().id(), motivo.strip());
		return resumo(venda);
	}

	/**
	 * Devolve uma venda, toda ou parte (RF15). A usuária escolhe se o valor sai da gaveta (dinheiro) ou vira
	 * crédito no cadastro da cliente (RF51, RN15). Só dentro do prazo de troca das configurações (RN22).
	 * Venda com parte no crediário só devolve em crédito: ele pode abater as parcelas.
	 */
	public DevolucaoResumo devolver(Long vendaId, NovaDevolucao nova) {
		Venda venda = buscar(vendaId);
		if (venda.estaCancelada()) {
			throw new RegraDeNegocioException("Esta venda foi cancelada; não há o que devolver.");
		}
		int prazo = configuracoes.prazoTrocaDias();
		LocalDate dataDaCompra = venda.getRegistradaEm().toLocalDate();
		if (ChronoUnit.DAYS.between(dataDaCompra, LocalDate.now()) > prazo) {
			throw new RegraDeNegocioException("Esta venda é de %s e já passou o prazo de troca de %d %s."
					.formatted(Datas.formatar(dataDaCompra), prazo, prazo == 1 ? "dia" : "dias"));
		}
		BigDecimal valor = Dinheiro.normalizar(nova.valor());
		BigDecimal jaDevolvido = totalDevolvido(vendaId);
		BigDecimal resta = venda.getValorTotal().subtract(jaDevolvido);
		if (valor.compareTo(resta) > 0) {
			throw new RegraDeNegocioException(jaDevolvido.signum() > 0
					? "Desta venda ainda dá para devolver %s (já foram devolvidos %s)."
							.formatted(Dinheiro.formatar(resta), Dinheiro.formatar(jaDevolvido))
					: "O valor é maior que o da venda (%s).".formatted(Dinheiro.formatar(venda.getValorTotal())));
		}
		String motivo = nova.motivo().strip();
		Long idUsuaria = usuarioAtual.obter().id();

		if (nova.destino() == DestinoDaDevolucao.DINHEIRO) {
			if (venda.valorNoCrediario().signum() > 0) {
				throw new RegraDeNegocioException(
						"Esta venda teve parte no crediário. Devolva em crédito: ele pode abater as parcelas.");
			}
			Long sessaoId = caixa.exigirSessaoAberta();
			BigDecimal naGaveta = caixa.dinheiroEsperadoNaGaveta(sessaoId);
			if (valor.compareTo(naGaveta) > 0) {
				throw new RegraDeNegocioException(("Não há dinheiro suficiente na gaveta para devolver %s (esperado na gaveta: %s). "
						+ "Registre um suprimento ou devolva em crédito.").formatted(Dinheiro.formatar(valor),
								Dinheiro.formatar(naGaveta)));
			}
			return resumo(devolucoes.save(Devolucao.emDinheiro(vendaId, valor, motivo, sessaoId, idUsuaria)), null);
		}

		Long clienteId = venda.getClienteId() != null ? venda.getClienteId() : nova.clienteId();
		if (clienteId == null) {
			throw new RegraDeNegocioException("Esta venda foi sem cliente. Escolha a cliente que vai ficar com o crédito.");
		}
		crediario.exigirClienteAtiva(clienteId);
		Devolucao devolucao = devolucoes.save(Devolucao.emCredito(vendaId, valor, motivo, clienteId, idUsuaria));
		return resumo(devolucao, creditos.creditarDevolucao(clienteId, valor, devolucao.getId(), vendaId));
	}

	private BigDecimal totalDevolvido(Long vendaId) {
		return Dinheiro.somar(devolucoes.findByVendaIdOrderByRegistradaEmAscIdAsc(vendaId).stream()
				.map(Devolucao::getValor).toList());
	}

	static DevolucaoResumo resumo(Devolucao d, BigDecimal saldoDeCredito) {
		return new DevolucaoResumo(d.getId(), d.getVendaId(), d.getValor(), d.getMotivo(), d.getDestino(), d.getClienteId(),
				d.getRegistradaEm(), d.getRegistradaPor(), saldoDeCredito);
	}

	/** Comprovante não fiscal para imprimir ou mandar pelo WhatsApp (RF16). Pode ser reimpresso a qualquer hora. */
	@Transactional(readOnly = true)
	public ComprovanteDeVenda comprovante(Long id) {
		Venda venda = buscar(id);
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

	private Venda buscar(Long id) {
		return vendas.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Venda não encontrada."));
	}

	/** Venda acabada de registrar: ainda não tem devolução. */
	private VendaResumo resumo(Venda v, ContaResumo conta) {
		return resumo(v, conta, List.of());
	}

	private VendaResumo resumo(Venda v, ContaResumo conta, List<DevolucaoResumo> devolvidas) {
		List<PagamentoResumo> pagamentos = v.getPagamentos().stream()
				.map(p -> new PagamentoResumo(p.getForma(), p.getForma().destino(), p.getValor(), p.getParcelasCartao()))
				.toList();
		return new VendaResumo(v.getId(), v.getSessaoCaixaId(), v.getRegistradaEm(), v.getRegistradaPor(),
				v.getValorTotal(), v.getDescricao(), v.getClienteId(), pagamentos, v.getDinheiroRecebido(), v.getTroco(),
				v.getSituacao().name(), v.getCanceladaEm(), v.getCanceladaPor(), v.getMotivoCancelamento(), conta,
				Dinheiro.somar(devolvidas.stream().map(DevolucaoResumo::valor).toList()), devolvidas);
	}

}
