package br.com.carolmoda.relatorios.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.caixa.dto.DestinoDoDinheiro;
import br.com.carolmoda.caixa.dto.FormaDePagamento;
import br.com.carolmoda.caixa.dto.SangriaOuSuprimento;
import br.com.carolmoda.caixa.dto.SangriasESuprimentos;
import br.com.carolmoda.caixa.service.CaixaService;
import br.com.carolmoda.crediario.dto.ContasAReceber;
import br.com.carolmoda.crediario.dto.PagamentoNoPeriodo;
import br.com.carolmoda.crediario.dto.RecebidoPorForma;
import br.com.carolmoda.crediario.service.ConsultaDoCrediario;
import br.com.carolmoda.relatorios.dto.DiaDoMovimento;
import br.com.carolmoda.relatorios.dto.LancamentoDoMovimento;
import br.com.carolmoda.relatorios.dto.LinhaDoMovimento;
import br.com.carolmoda.relatorios.dto.MovimentoDetalhado;
import br.com.carolmoda.relatorios.dto.MovimentoFinanceiro;
import br.com.carolmoda.relatorios.dto.RelatorioDeVendas;
import br.com.carolmoda.relatorios.dto.TotalNoDestino;
import br.com.carolmoda.relatorios.dto.VendasDaUsuaria;
import br.com.carolmoda.seguranca.service.UsuarioService;
import br.com.carolmoda.shared.exception.RegraDeNegocioException;
import br.com.carolmoda.shared.util.Dinheiro;
import br.com.carolmoda.vendas.dto.DestinoDaDevolucao;
import br.com.carolmoda.vendas.dto.DevolucaoResumo;
import br.com.carolmoda.vendas.dto.PagamentoResumo;
import br.com.carolmoda.vendas.dto.ResumoDeVendas;
import br.com.carolmoda.vendas.dto.TotalPorFormaDeVenda;
import br.com.carolmoda.vendas.dto.VendaResumo;
import br.com.carolmoda.vendas.service.ConsultaDeVendas;
import br.com.carolmoda.vendas.service.VendaService;
import lombok.RequiredArgsConstructor;

/** Relatórios da tela Relatórios (RF31–RF33). Os períodos incluem os dois dias informados. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class RelatorioService {

	private static final long PERIODO_MAXIMO_DIAS = 366;
	private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

	private final ConsultaDeVendas vendas;
	private final ConsultaDoCrediario crediario;
	private final CaixaService caixa;
	private final UsuarioService usuarios;
	private final VendaService vendasDoDia;

	/** Vendas por período, forma de pagamento e vendedora (RF31). */
	public RelatorioDeVendas vendas(LocalDate de, LocalDate ate) {
		conferirPeriodo(de, ate);
		ResumoDeVendas resumo = vendas.resumo(de, ate);
		List<VendasDaUsuaria> porUsuaria = vendas.porUsuaria(de, ate).stream()
				.map(u -> new VendasDaUsuaria(u.idUsuaria(), usuarios.nome(u.idUsuaria()), u.quantidade(), u.total()))
				.sorted(Comparator.comparing(VendasDaUsuaria::total).reversed()).toList();
		return new RelatorioDeVendas(de, ate, resumo, Calculos.media(resumo.total(), resumo.quantidade()),
				DashboardService.ordenar(vendas.porForma(de, ate)), porUsuaria, vendas.porDia(de, ate));
	}

	/**
	 * Movimento financeiro (RF32): o que entrou (vendas, menos a parte a prazo, e pagamentos de crediário) e o que saiu
	 * (sangrias e estornos), com o saldo de cada destino do dinheiro.
	 */
	public MovimentoFinanceiro movimento(LocalDate de, LocalDate ate) {
		conferirPeriodo(de, ate);
		return montarMovimento(de, ate, vendas.porForma(de, ate), crediario.entradasPorForma(de, ate),
				caixa.sangriasESuprimentos(de, ate), vendas.devolucoesDoPeriodo(de, ate), crediario.estornosPorForma(de, ate));
	}

	/**
	 * As contas do movimento, sem consultar nada: recebe os totais já buscados. O movimento do período usa os totais do
	 * banco; o movimento detalhado calcula os de cada dia a partir dos lançamentos que já carregou, com as mesmas regras.
	 */
	private static MovimentoFinanceiro montarMovimento(LocalDate de, LocalDate ate, List<TotalPorFormaDeVenda> vendasPorForma,
			List<RecebidoPorForma> entradasDoCrediario, SangriasESuprimentos movs, List<DevolucaoResumo> devolucoes,
			List<RecebidoPorForma> estornosDoCrediario) {
		List<LinhaDoMovimento> entradas = new ArrayList<>();
		List<LinhaDoMovimento> saidas = new ArrayList<>();
		BigDecimal noCrediario = Dinheiro.ZERO;
		for (TotalPorFormaDeVenda f : DashboardService.ordenar(vendasPorForma)) {
			if (f.forma() == FormaDePagamento.CREDIARIO) {
				noCrediario = f.valor();
			}
			else if (f.forma().entraNoCaixa()) {
				entradas.add(linha("VENDA", "Vendas", f.forma(), f.quantidade(), f.valor()));
			}
		}
		// pagar com o crédito da cliente não traz dinheiro novo: fica fora das entradas e das saídas
		for (RecebidoPorForma r : ordenarRecebido(entradasDoCrediario)) {
			if (!r.forma().entraNoCaixa()) {
				continue;
			}
			entradas.add(linha("RECEBIMENTO_CREDIARIO", "Pagamentos de crediário", r.forma(), r.quantidade(), r.valor()));
		}
		if (movs.quantidadeDeSuprimentos() > 0) {
			entradas.add(new LinhaDoMovimento("SUPRIMENTO", "Suprimentos", null, DestinoDoDinheiro.GAVETA,
					movs.quantidadeDeSuprimentos(), movs.suprimentos()));
		}
		if (movs.quantidadeDeSangrias() > 0) {
			saidas.add(new LinhaDoMovimento("SANGRIA", "Sangrias", null, DestinoDoDinheiro.GAVETA,
					movs.quantidadeDeSangrias(), movs.sangrias()));
		}
		List<DevolucaoResumo> emDinheiro = devolucoes.stream()
				.filter(d -> d.destino() == DestinoDaDevolucao.DINHEIRO).toList();
		if (!emDinheiro.isEmpty()) {
			saidas.add(new LinhaDoMovimento("DEVOLUCAO", "Devoluções de venda · Dinheiro", FormaDePagamento.DINHEIRO,
					DestinoDoDinheiro.GAVETA, emDinheiro.size(),
					Dinheiro.somar(emDinheiro.stream().map(DevolucaoResumo::valor).toList())));
		}
		for (RecebidoPorForma e : ordenarRecebido(estornosDoCrediario)) {
			if (!e.forma().entraNoCaixa()) {
				continue;
			}
			saidas.add(linha("ESTORNO_DE_RECEBIMENTO", "Estornos de pagamento de crediário", e.forma(), e.quantidade(), e.valor()));
		}

		BigDecimal totalEntradas = Dinheiro.somar(entradas.stream().map(LinhaDoMovimento::valor).toList());
		BigDecimal totalSaidas = Dinheiro.somar(saidas.stream().map(LinhaDoMovimento::valor).toList());
		Map<DestinoDoDinheiro, BigDecimal[]> destinos = new EnumMap<>(DestinoDoDinheiro.class);
		for (DestinoDoDinheiro d : DestinoDoDinheiro.values()) {
			destinos.put(d, new BigDecimal[] { Dinheiro.ZERO, Dinheiro.ZERO });
		}
		entradas.forEach(l -> destinos.get(l.destino())[0] = destinos.get(l.destino())[0].add(l.valor()));
		saidas.forEach(l -> destinos.get(l.destino())[1] = destinos.get(l.destino())[1].add(l.valor()));
		List<TotalNoDestino> porDestino = destinos.entrySet().stream()
				.map(e -> new TotalNoDestino(e.getKey(), e.getValue()[0], e.getValue()[1], e.getValue()[0].subtract(e.getValue()[1])))
				.toList();
		return new MovimentoFinanceiro(de, ate, entradas, saidas, totalEntradas, totalSaidas,
				totalEntradas.subtract(totalSaidas), porDestino, noCrediario);
	}

	/** Totais de um dia a partir dos lançamentos já carregados: as mesmas somas das consultas do movimento (RF32). */
	private static MovimentoFinanceiro movimentoDoDia(LocalDate dia, List<VendaResumo> vendasDoPeriodo,
			List<PagamentoNoPeriodo> pagamentos, List<PagamentoNoPeriodo> estornos, List<DevolucaoResumo> devolucoes,
			List<SangriaOuSuprimento> movimentosDoCaixa) {
		Predicate<LocalDateTime> noDia = em -> em.toLocalDate().equals(dia);
		List<PagamentoResumo> pagamentosDasVendas = vendasDoPeriodo.stream()
				.filter(v -> v.canceladaEm() == null && noDia.test(v.registradaEm()))
				.flatMap(v -> v.pagamentos().stream()).toList();
		List<TotalPorFormaDeVenda> porForma = pagamentosDasVendas.stream()
				.collect(Collectors.groupingBy(PagamentoResumo::forma, LinkedHashMap::new, Collectors.toList()))
				.entrySet().stream()
				.map(e -> new TotalPorFormaDeVenda(e.getKey(), e.getValue().size(),
						Dinheiro.somar(e.getValue().stream().map(PagamentoResumo::valor).toList())))
				.toList();
		List<SangriaOuSuprimento> movs = movimentosDoCaixa.stream().filter(m -> noDia.test(m.registradoEm())).toList();
		List<SangriaOuSuprimento> sangrias = movs.stream().filter(SangriaOuSuprimento::sangria).toList();
		List<SangriaOuSuprimento> suprimentos = movs.stream().filter(m -> !m.sangria()).toList();
		SangriasESuprimentos totaisDoCaixa = new SangriasESuprimentos(sangrias.size(),
				Dinheiro.somar(sangrias.stream().map(SangriaOuSuprimento::valor).toList()), suprimentos.size(),
				Dinheiro.somar(suprimentos.stream().map(SangriaOuSuprimento::valor).toList()));
		return montarMovimento(dia, dia, porForma, porForma(pagamentos, noDia), totaisDoCaixa,
				devolucoes.stream().filter(d -> noDia.test(d.registradaEm())).toList(), porForma(estornos, noDia));
	}

	private static List<RecebidoPorForma> porForma(List<PagamentoNoPeriodo> lista, Predicate<LocalDateTime> noDia) {
		return lista.stream().filter(p -> noDia.test(p.em()))
				.collect(Collectors.groupingBy(PagamentoNoPeriodo::forma, LinkedHashMap::new, Collectors.toList()))
				.entrySet().stream()
				.map(e -> new RecebidoPorForma(e.getKey(), e.getValue().size(),
						Dinheiro.somar(e.getValue().stream().map(PagamentoNoPeriodo::valor).toList())))
				.toList();
	}

	/**
	 * Movimento separado por dia, com a lista de cada lançamento e o total do período, para exportar em PDF ou Excel.
	 * Os totais de cada dia são os mesmos do movimento financeiro (RF32).
	 */
	public MovimentoDetalhado movimentoDetalhado(LocalDate de, LocalDate ate) {
		conferirPeriodo(de, ate);
		Map<Long, String> nomesDasUsuarias = new HashMap<>();
		Function<Long, String> nomeDa = id -> id == null ? "" : nomesDasUsuarias.computeIfAbsent(id, usuarios::nome);

		Map<LocalDate, List<LancamentoDoMovimento>> porDia = new TreeMap<>();
		Function<LocalDateTime, List<LancamentoDoMovimento>> doDia = em -> porDia.computeIfAbsent(em.toLocalDate(),
				d -> new ArrayList<>());

		List<VendaResumo> vendasDoPeriodo = vendasDoDia.doPeriodo(de, ate);
		List<PagamentoNoPeriodo> pagamentosDoCrediario = crediario.pagamentosDoPeriodo(de, ate);
		List<PagamentoNoPeriodo> estornosDoCrediario = crediario.estornosDoPeriodo(de, ate);
		List<DevolucaoResumo> devolucoesDoPeriodo = vendas.devolucoesDoPeriodo(de, ate);
		List<SangriaOuSuprimento> movimentosDoCaixa = caixa.movimentosDoPeriodo(de, ate);
		Map<Long, String> clientes = crediario.nomesDasClientes(
				vendasDoPeriodo.stream().map(VendaResumo::clienteId).filter(Objects::nonNull).toList());
		for (VendaResumo v : vendasDoPeriodo) {
			String detalhe = juntar(clientes.get(v.clienteId()), v.descricao());
			String observacao = v.canceladaEm() == null ? null
					: "Venda de %s cancelada às %s — não conta".formatted(Dinheiro.formatar(v.valorTotal()),
							v.canceladaEm().format(HORA));
			for (PagamentoResumo p : v.pagamentos()) {
				boolean aPrazo = p.forma() == FormaDePagamento.CREDIARIO;
				boolean comCredito = p.forma() == FormaDePagamento.CREDITO_DA_CLIENTE;
				boolean conta = v.canceladaEm() == null;
				String obs = observacao != null ? observacao : comCredito ? "Pago com crédito da cliente" : null;
				if (conta && p.forma() == FormaDePagamento.DINHEIRO && v.troco() != null && v.troco().signum() > 0) {
					obs = "Recebeu %s, troco %s".formatted(Dinheiro.formatar(v.dinheiroRecebido()), Dinheiro.formatar(v.troco()));
				}
				doDia.apply(v.registradaEm()).add(new LancamentoDoMovimento(v.registradaEm(), "Venda nº " + v.id(), detalhe,
						p.forma(), conta && !aPrazo && !comCredito ? p.valor() : null, null, conta && aPrazo ? p.valor() : null,
						nomeDa.apply(v.registradaPor()), obs));
			}
		}
		for (PagamentoNoPeriodo p : pagamentosDoCrediario) {
			boolean dinheiroNovo = p.forma().entraNoCaixa();
			String obs = juntar(dinheiroNovo ? null : "Pago com crédito da cliente", p.estornadoDepois() ? "Estornado depois" : null);
			doDia.apply(p.em()).add(new LancamentoDoMovimento(p.em(), "Pagamento de crediário", p.cliente(), p.forma(),
					dinheiroNovo ? p.valor() : null, null, null, nomeDa.apply(p.feitoPor()), obs));
		}
		for (PagamentoNoPeriodo e : estornosDoCrediario) {
			boolean dinheiroNovo = e.forma().entraNoCaixa();
			doDia.apply(e.em()).add(new LancamentoDoMovimento(e.em(), "Estorno de pagamento", e.cliente(), e.forma(),
					null, dinheiroNovo ? e.valor() : null, null, nomeDa.apply(e.feitoPor()),
					juntar(e.motivoDoEstorno(), dinheiroNovo ? null : "o crédito voltou para a cliente")));
		}
		Map<Long, String> clientesDasDevolucoes = crediario.nomesDasClientes(
				devolucoesDoPeriodo.stream().map(DevolucaoResumo::clienteId).filter(Objects::nonNull).toList());
		for (DevolucaoResumo d : devolucoesDoPeriodo) {
			boolean emDinheiro = d.destino() == DestinoDaDevolucao.DINHEIRO;
			doDia.apply(d.registradaEm()).add(new LancamentoDoMovimento(d.registradaEm(), "Devolução da venda nº " + d.vendaId(),
					d.motivo(), emDinheiro ? FormaDePagamento.DINHEIRO : FormaDePagamento.CREDITO_DA_CLIENTE, null,
					emDinheiro ? d.valor() : null, null, nomeDa.apply(d.registradaPor()),
					emDinheiro ? null : "Virou crédito de %s: %s".formatted(clientesDasDevolucoes.get(d.clienteId()),
							Dinheiro.formatar(d.valor()))));
		}
		for (SangriaOuSuprimento m : movimentosDoCaixa) {
			boolean sangria = m.sangria();
			doDia.apply(m.registradoEm()).add(new LancamentoDoMovimento(m.registradoEm(), sangria ? "Sangria" : "Suprimento",
					m.motivo(), null, sangria ? null : m.valor(), sangria ? m.valor() : null, null,
					nomeDa.apply(m.registradoPor()), null));
		}

		List<DiaDoMovimento> dias = porDia.entrySet().stream()
				.map(e -> new DiaDoMovimento(e.getKey(),
						movimentoDoDia(e.getKey(), vendasDoPeriodo, pagamentosDoCrediario, estornosDoCrediario,
								devolucoesDoPeriodo, movimentosDoCaixa),
						e.getValue().stream().sorted(Comparator.comparing(LancamentoDoMovimento::em)).toList()))
				.toList();
		return new MovimentoDetalhado(de, ate, dias, movimento(de, ate));
	}

	private static String juntar(String... partes) {
		String texto = java.util.Arrays.stream(partes).filter(t -> t != null && !t.isBlank())
				.collect(Collectors.joining(" · "));
		return texto.isEmpty() ? null : texto;
	}

	/** Contas a receber do crediário hoje (RF33). */
	public ContasAReceber contasAReceber() {
		return crediario.contasAReceber();
	}

	private static LinhaDoMovimento linha(String tipo, String descricao, FormaDePagamento forma, long quantidade,
			BigDecimal valor) {
		return new LinhaDoMovimento(tipo, descricao + " · " + forma.descricao(), forma, forma.destino(), quantidade, valor);
	}

	private static List<RecebidoPorForma> ordenarRecebido(List<RecebidoPorForma> lista) {
		return lista.stream().sorted(Comparator.comparing(RecebidoPorForma::forma)).toList();
	}

	private static void conferirPeriodo(LocalDate de, LocalDate ate) {
		if (ate.isBefore(de)) {
			throw new RegraDeNegocioException("A data final precisa ser igual ou depois da inicial.");
		}
		if (ChronoUnit.DAYS.between(de, ate) >= PERIODO_MAXIMO_DIAS) {
			throw new RegraDeNegocioException("Escolha um período de até um ano.");
		}
	}

}
