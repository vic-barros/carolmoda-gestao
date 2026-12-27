package br.com.carolmoda.crediario.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.caixa.dto.FormaDePagamento;
import br.com.carolmoda.crediario.dto.AbatimentoDoRecibo;
import br.com.carolmoda.crediario.dto.ContaResumo;
import br.com.carolmoda.crediario.dto.ContasAReceber;
import br.com.carolmoda.crediario.dto.CreditoDaCliente;
import br.com.carolmoda.crediario.dto.ExtratoDaCliente;
import br.com.carolmoda.crediario.dto.FaixaDeAtraso;
import br.com.carolmoda.crediario.dto.PagamentoNoPeriodo;
import br.com.carolmoda.crediario.dto.ParcelaEmAberto;
import br.com.carolmoda.crediario.dto.ParcelaResumo;
import br.com.carolmoda.crediario.dto.RecebidoNoDia;
import br.com.carolmoda.crediario.dto.RecebidoPorForma;
import br.com.carolmoda.crediario.dto.RecebimentoResumo;
import br.com.carolmoda.crediario.dto.ReciboDePagamento;
import br.com.carolmoda.crediario.dto.SituacaoDaParcela;
import br.com.carolmoda.crediario.model.Cliente;
import br.com.carolmoda.crediario.model.ContaCrediario;
import br.com.carolmoda.crediario.model.EstornoRecebimento;
import br.com.carolmoda.crediario.model.Parcela;
import br.com.carolmoda.crediario.model.RecebimentoCrediario;
import br.com.carolmoda.crediario.repository.ContaCrediarioRepository;
import br.com.carolmoda.crediario.repository.EstornoRecebimentoRepository;
import br.com.carolmoda.crediario.repository.ParcelaRepository;
import br.com.carolmoda.crediario.repository.RecebimentoCrediarioRepository;
import br.com.carolmoda.infra.dto.DadosDaLoja;
import br.com.carolmoda.infra.service.ConfiguracaoService;
import br.com.carolmoda.seguranca.service.UsuarioService;
import br.com.carolmoda.shared.exception.RecursoNaoEncontradoException;
import br.com.carolmoda.shared.util.Datas;
import br.com.carolmoda.shared.util.Dinheiro;
import br.com.carolmoda.shared.util.WhatsApp;
import lombok.RequiredArgsConstructor;

/**
 * Telas de leitura do crediário: extrato, recibo, vencimentos, contas a receber e os totais do dashboard e dos
 * relatórios (RF21–RF23, RF32, RF33, RF58). Períodos incluem os dois dias informados.
 * <p>
 * Serviço só de leitura: como o guia permite para consultas, lê os repositórios do crediário direto para montar cada
 * tela em poucas consultas, e pede ao dono os dados de outro domínio (cliente, usuária, loja). Nunca grava.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ConsultaDoCrediario {

	private static final LocalDate INICIO_DOS_TEMPOS = LocalDate.of(2000, 1, 1);
	private static final LocalDate FIM_DOS_TEMPOS = LocalDate.of(2999, 12, 31);

	private final ContaCrediarioRepository contas;
	private final ParcelaRepository parcelas;
	private final RecebimentoCrediarioRepository recebimentos;
	private final EstornoRecebimentoRepository estornos;
	private final ClienteService clientes;
	private final CreditoService creditos;
	private final UsuarioService usuarios;
	private final ConfiguracaoService configuracoes;

	private final Clock relogio;

	/** Pagamentos de crediário que valem (sem os estornados), por dia. */
	public List<RecebidoNoDia> recebidoPorDia(LocalDate de, LocalDate ate) {
		return recebimentos.recebidoPorDia(de.atStartOfDay(), ate.plusDays(1).atStartOfDay()).stream()
				.map(d -> new RecebidoNoDia(d.getData(), d.getQuantidade(), Dinheiro.normalizar(d.getValor()))).toList();
	}

	/** Pagamentos de crediário que valem (sem os estornados), por forma. */
	public List<RecebidoPorForma> recebidoPorForma(LocalDate de, LocalDate ate) {
		return converter(recebimentos.recebidoPorForma(de.atStartOfDay(), ate.plusDays(1).atStartOfDay()));
	}

	/** Tudo o que entrou em pagamentos de crediário no período, inclusive o que foi estornado depois (RF32). */
	public List<RecebidoPorForma> entradasPorForma(LocalDate de, LocalDate ate) {
		return converter(recebimentos.entradasPorForma(de.atStartOfDay(), ate.plusDays(1).atStartOfDay()));
	}

	/** Estornos feitos no período, pela data do estorno (RF32). */
	public List<RecebidoPorForma> estornosPorForma(LocalDate de, LocalDate ate) {
		return converter(recebimentos.estornosPorForma(de.atStartOfDay(), ate.plusDays(1).atStartOfDay()));
	}

	/** Contas a receber hoje: total, vencido, a vencer e faixas de atraso (RF33). */
	public ContasAReceber contasAReceber() {
		LocalDate hoje = LocalDate.now(relogio);
		List<ParcelaEmAberto> abertas = parcelasEmAberto(null, null, null, null);
		Map<String, String> nomes = new LinkedHashMap<>();
		nomes.put("A_VENCER", "A vencer");
		nomes.put("ATE_30_DIAS", "Vencido até 30 dias");
		nomes.put("DE_31_A_60_DIAS", "Vencido de 31 a 60 dias");
		nomes.put("MAIS_DE_60_DIAS", "Vencido há mais de 60 dias");
		Map<String, long[]> contagem = new LinkedHashMap<>();
		Map<String, BigDecimal> valores = new LinkedHashMap<>();
		nomes.keySet().forEach(k -> {
			contagem.put(k, new long[1]);
			valores.put(k, Dinheiro.ZERO);
		});
		for (ParcelaEmAberto p : abertas) {
			String faixa = faixa(p);
			contagem.get(faixa)[0]++;
			valores.merge(faixa, p.saldo(), BigDecimal::add);
		}
		List<FaixaDeAtraso> faixas = nomes.entrySet().stream()
				.map(e -> new FaixaDeAtraso(e.getKey(), e.getValue(), contagem.get(e.getKey())[0], valores.get(e.getKey())))
				.toList();
		BigDecimal aVencer = valores.get("A_VENCER");
		BigDecimal total = Dinheiro.somar(valores.values());
		return new ContasAReceber(hoje, total, total.subtract(aVencer), aVencer, abertas.size(),
				abertas.stream().map(ParcelaEmAberto::clienteId).distinct().count(), faixas);
	}

	private static String faixa(ParcelaEmAberto p) {
		if (p.situacao() != SituacaoDaParcela.VENCIDA) {
			return "A_VENCER";
		}
		if (p.diasDeAtraso() <= 30) {
			return "ATE_30_DIAS";
		}
		return p.diasDeAtraso() <= 60 ? "DE_31_A_60_DIAS" : "MAIS_DE_60_DIAS";
	}

	private static List<RecebidoPorForma> converter(List<RecebimentoCrediarioRepository.PorForma> lista) {
		return lista.stream().map(f -> new RecebidoPorForma(FormaDePagamento.valueOf(f.getForma()), f.getQuantidade(),
				Dinheiro.normalizar(f.getValor()))).toList();
	}


	/** Cada pagamento de crediário recebido no período, estornado depois ou não (exportação do movimento). */
	public List<PagamentoNoPeriodo> pagamentosDoPeriodo(LocalDate de, LocalDate ate) {
		List<RecebimentoCrediario> lista = recebimentos
				.findByRecebidoEmGreaterThanEqualAndRecebidoEmLessThanOrderByRecebidoEmAscIdAsc(de.atStartOfDay(),
						ate.plusDays(1).atStartOfDay());
		var estornados = estornos.findByRecebimentoIdIn(lista.stream().map(RecebimentoCrediario::getId).toList())
				.stream().map(EstornoRecebimento::getRecebimentoId).collect(Collectors.toSet());
		Map<Long, String> nomes = nomesDasClientes(lista.stream().map(RecebimentoCrediario::getClienteId).toList());
		return lista.stream().map(r -> new PagamentoNoPeriodo(r.getId(), r.getRecebidoEm(), r.getClienteId(),
				nomes.get(r.getClienteId()), r.getForma(), r.getValor(), r.getRecebidoPor(),
				estornados.contains(r.getId()), null)).toList();
	}

	/** Cada estorno feito no período, pela data do estorno (exportação do movimento). */
	public List<PagamentoNoPeriodo> estornosDoPeriodo(LocalDate de, LocalDate ate) {
		List<EstornoRecebimento> lista = estornos
				.findByEstornadoEmGreaterThanEqualAndEstornadoEmLessThanOrderByEstornadoEmAscIdAsc(de.atStartOfDay(),
						ate.plusDays(1).atStartOfDay());
		Map<Long, RecebimentoCrediario> porId = recebimentos
				.findAllById(lista.stream().map(EstornoRecebimento::getRecebimentoId).toList()).stream()
				.collect(Collectors.toMap(RecebimentoCrediario::getId, Function.identity()));
		Map<Long, String> nomes = nomesDasClientes(porId.values().stream().map(RecebimentoCrediario::getClienteId).toList());
		return lista.stream().map(e -> {
			RecebimentoCrediario r = porId.get(e.getRecebimentoId());
			return new PagamentoNoPeriodo(r.getId(), e.getEstornadoEm(), r.getClienteId(), nomes.get(r.getClienteId()),
					r.getForma(), r.getValor(), e.getEstornadoPor(), false, e.getMotivo());
		}).toList();
	}

	/** Nome de cada cliente pelo id. */
	public Map<Long, String> nomesDasClientes(Collection<Long> ids) {
		return clientes.nomes(ids);
	}

	/** Crédito da cliente na loja: saldo e movimentos (RF51). */
	public CreditoDaCliente credito(Long clienteId) {
		clientes.buscarEntidade(clienteId);
		return creditos.extrato(clienteId);
	}

	/** Extrato da cliente: contas, parcelas, pagamentos e saldo devedor (RF21). */
	public ExtratoDaCliente extrato(Long clienteId) {
		Cliente cliente = clientes.buscarEntidade(clienteId);
		LocalDate hoje = LocalDate.now(relogio);
		List<ContaCrediario> lista = contas.findByClienteIdOrderByDataDaCompraAscCriadaEmAscIdAsc(clienteId);
		List<Parcela> todas = lista.stream().flatMap(c -> c.getParcelas().stream()).toList();
		Map<Long, BigDecimal> pago = ResumosDoCrediario.pagoPorParcela(recebimentos, todas);

		List<ContaResumo> contasResumo = lista.stream().map(c -> ResumosDoCrediario.resumo(c, pago, hoje)).toList();
		BigDecimal saldoDevedor = Dinheiro.somar(contasResumo.stream().map(ContaResumo::saldo).toList());
		BigDecimal totalVencido = Dinheiro.somar(contasResumo.stream().flatMap(c -> c.parcelas().stream())
				.filter(p -> p.situacao() == SituacaoDaParcela.VENCIDA).map(ParcelaResumo::saldo).toList());

		Map<Long, Parcela> porId = todas.stream().collect(Collectors.toMap(Parcela::getId, Function.identity()));
		List<RecebimentoCrediario> doCliente = recebimentos.findByClienteIdOrderByRecebidoEmAscIdAsc(clienteId);
		Map<Long, EstornoRecebimento> estornados = doCliente.isEmpty() ? Map.of()
				: estornos.findByRecebimentoIdIn(doCliente.stream().map(RecebimentoCrediario::getId).toList()).stream()
						.collect(Collectors.toMap(EstornoRecebimento::getRecebimentoId, Function.identity()));
		List<RecebimentoResumo> pagamentos = doCliente.stream()
				.map(r -> ResumosDoCrediario.resumo(r, porId, estornados.get(r.getId()), null)).toList();

		return new ExtratoDaCliente(clientes.obter(clienteId), saldoDevedor, totalVencido, contasResumo, pagamentos);
	}

	/**
	 * Recibo de um pagamento (RF23), para imprimir ou mandar pelo WhatsApp. Pode ser reimpresso a qualquer hora;
	 * o saldo e o próximo vencimento são os do dia da emissão.
	 */
	public ReciboDePagamento recibo(Long recebimentoId) {
		RecebimentoCrediario r = recebimentos.findById(recebimentoId)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Recebimento não encontrado."));
		Cliente cliente = clientes.buscarEntidade(r.getClienteId());
		LocalDate hoje = LocalDate.now(relogio);
		List<ContaCrediario> doCliente = contas.findByClienteIdOrderByDataDaCompraAscCriadaEmAscIdAsc(cliente.getId());
		Map<Long, Parcela> porId = doCliente.stream().flatMap(c -> c.getParcelas().stream())
				.collect(Collectors.toMap(Parcela::getId, Function.identity()));
		List<AbatimentoDoRecibo> abatimentos = r.getAbatimentos().stream().map(a -> {
			Parcela p = porId.get(a.getParcelaId());
			return new AbatimentoDoRecibo(p.getNumero(), p.getConta().getNumeroParcelas(),
					p.getConta().getDataDaCompra(), p.getVencimento(), a.getValor());
		}).toList();

		List<Parcela> abertas = doCliente.stream().filter(c -> !c.estaCancelada()).flatMap(c -> c.getParcelas().stream())
				.collect(Collectors.toCollection(ArrayList::new));
		Map<Long, BigDecimal> pago = ResumosDoCrediario.pagoPorParcela(recebimentos, abertas);
		abertas.removeIf(p -> ResumosDoCrediario.saldo(p, pago).signum() == 0);
		abertas.sort(ResumosDoCrediario.MAIS_ANTIGA_PRIMEIRO);
		BigDecimal saldoDevedor = Dinheiro.somar(abertas.stream().map(p -> ResumosDoCrediario.saldo(p, pago)).toList());
		Parcela proxima = abertas.isEmpty() ? null : abertas.getFirst();
		boolean estornado = estornos.existsByRecebimentoId(recebimentoId);
		DadosDaLoja loja = configuracoes.dadosDaLoja();

		String texto = textoDoRecibo(loja, cliente.getNome(), r, abatimentos, hoje, saldoDevedor, proxima,
				proxima == null ? null : ResumosDoCrediario.saldo(proxima, pago), estornado);
		return new ReciboDePagamento(loja, r.getId(), r.getRecebidoEm(), usuarios.nome(r.getRecebidoPor()),
				cliente.getId(), cliente.getNome(), r.getValor(), r.getForma(), r.getDinheiroRecebido(), r.getTroco(), abatimentos, hoje,
				saldoDevedor, proxima == null ? null : proxima.getVencimento(),
				proxima == null ? null : ResumosDoCrediario.saldo(proxima, pago), estornado, texto, WhatsApp.link(cliente.getTelefone(), texto));
	}
	private static String textoDoRecibo(DadosDaLoja loja, String cliente, RecebimentoCrediario r,
			List<AbatimentoDoRecibo> abatimentos, LocalDate hoje, BigDecimal saldo, Parcela proxima,
			BigDecimal valorProxima, boolean estornado) {
		StringBuilder t = new StringBuilder();
		t.append('*').append(loja.nomeDaLoja()).append("* · recibo de pagamento\n");
		if (estornado) {
			t.append("PAGAMENTO ESTORNADO\n");
		}
		t.append(cliente).append(", recebemos ").append(Dinheiro.formatar(r.getValor())).append(" em ")
				.append(Datas.formatar(r.getRecebidoEm())).append(" (").append(r.getForma().descricao()).append(").\n");
		t.append("Abateu:\n");
		abatimentos.forEach(a -> t.append(a.numero()).append('/').append(a.totalDeParcelas()).append(" da compra de ")
				.append(Datas.formatar(a.dataDaCompra())).append(": ").append(Dinheiro.formatar(a.valor())).append('\n'));
		t.append("Saldo em ").append(Datas.formatar(hoje)).append(": ").append(Dinheiro.formatar(saldo)).append('\n');
		if (proxima != null) {
			t.append("Próximo vencimento: ").append(Datas.formatar(proxima.getVencimento())).append(", ")
					.append(Dinheiro.formatar(valorProxima)).append('\n');
		}
		t.append("Obrigada!");
		return t.toString();
	}

	/**
	 * Parcelas não pagas, com vencimento no período (RF22). Sem período, todas. A situação filtra
	 * vencidas, as que vencem hoje ou as que estão a vencer.
	 */
	public List<ParcelaEmAberto> parcelasEmAberto(LocalDate de, LocalDate ate, Long clienteId,
			SituacaoDaParcela situacao) {
		LocalDate hoje = LocalDate.now(relogio);
		List<Parcela> doPeriodo = parcelas.doPeriodo(de != null ? de : INICIO_DOS_TEMPOS,
				ate != null ? ate : FIM_DOS_TEMPOS, clienteId, ContaCrediario.Situacao.ABERTA);
		Map<Long, BigDecimal> pago = ResumosDoCrediario.pagoPorParcela(recebimentos, doPeriodo);
		Map<Long, Cliente> donas = clientes.porIds(doPeriodo.stream().map(p -> p.getConta().getClienteId()).toList());

		return doPeriodo.stream()
				.map(p -> {
					ParcelaResumo r = ResumosDoCrediario.resumo(p, pago, hoje);
					Cliente c = donas.get(p.getConta().getClienteId());
					return new ParcelaEmAberto(p.getId(), p.getConta().getId(), c.getId(), c.getNome(), c.getTelefone(),
							p.getNumero(), p.getConta().getNumeroParcelas(), p.getVencimento(), p.getValor(), r.saldo(),
							r.situacao(), r.diasDeAtraso());
				})
				.filter(p -> p.situacao() != SituacaoDaParcela.PAGA)
				.filter(p -> situacao == null || p.situacao() == situacao)
				.toList();
	}

}
