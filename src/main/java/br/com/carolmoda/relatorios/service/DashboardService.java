package br.com.carolmoda.relatorios.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.caixa.dto.FormaDePagamento;
import br.com.carolmoda.crediario.dto.RecebidoNoDia;
import br.com.carolmoda.crediario.service.ConsultaDoCrediario;
import br.com.carolmoda.relatorios.dto.AnoDeVendas;
import br.com.carolmoda.relatorios.dto.Comparacao;
import br.com.carolmoda.relatorios.dto.DiaDeVendas;
import br.com.carolmoda.relatorios.dto.FormaComparada;
import br.com.carolmoda.relatorios.dto.MesDeVendas;
import br.com.carolmoda.relatorios.dto.MesNoAno;
import br.com.carolmoda.shared.exception.RegraDeNegocioException;
import br.com.carolmoda.shared.util.Dinheiro;
import br.com.carolmoda.vendas.dto.ResumoDeVendas;
import br.com.carolmoda.vendas.dto.TotalDoDia;
import br.com.carolmoda.vendas.dto.TotalPorFormaDeVenda;
import br.com.carolmoda.vendas.service.ConsultaDeVendas;
import br.com.carolmoda.vendas.service.VendaService;
import lombok.RequiredArgsConstructor;

/**
 * Dashboard da tela inicial (RF58–RF62): o dia, o mês com calendário e comparativos, e a evolução no ano.
 * Só vendas concluídas entram nos totais.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class DashboardService {

	private final ConsultaDeVendas vendas;
	private final VendaService vendaService;
	private final ConsultaDoCrediario crediario;

	/** Como foi o dia, comparado com o mesmo dia da semana anterior (RF58). */
	public DiaDeVendas dia(LocalDate data) {
		ResumoDeVendas resumo = vendas.resumo(data, data);
		ResumoDeVendas semanaPassada = vendas.resumo(data.minusDays(7), data.minusDays(7));
		List<RecebidoNoDia> recebido = crediario.recebidoPorDia(data, data);
		return new DiaDeVendas(data, resumo.total(), resumo.quantidade(), Calculos.media(resumo.total(), resumo.quantidade()),
				recebido.isEmpty() ? Dinheiro.ZERO : recebido.getFirst().valor(),
				recebido.isEmpty() ? 0 : recebido.getFirst().quantidade(), ordenar(vendas.porForma(data, data)),
				comparar(resumo, data.minusDays(7), data.minusDays(7), semanaPassada), vendaService.doDia(data));
	}

	/**
	 * Visão do mês (RF59–RF61). No mês atual, os totais vão até hoje, e os comparativos usam o mesmo período
	 * (dias 1 a hoje) no mês anterior e no mesmo mês do ano anterior.
	 */
	public MesDeVendas mes(int ano, int mes) {
		if (mes < 1 || mes > 12) {
			throw new RegraDeNegocioException("O mês precisa ser de 1 a 12.");
		}
		LocalDate hoje = LocalDate.now();
		YearMonth ym = YearMonth.of(ano, mes);
		LocalDate de = ym.atDay(1);
		if (de.isAfter(hoje)) {
			throw new RegraDeNegocioException("Esse mês ainda não começou.");
		}
		boolean parcial = YearMonth.from(hoje).equals(ym);
		LocalDate ate = parcial ? hoje : ym.atEndOfMonth();
		int dias = ate.getDayOfMonth();

		ResumoDeVendas resumo = vendas.resumo(de, ate);
		Map<LocalDate, TotalDoDia> doMes = vendas.porDia(de, ate).stream()
				.collect(Collectors.toMap(TotalDoDia::data, Function.identity()));
		List<TotalDoDia> porDia = new ArrayList<>();
		for (LocalDate d = de; !d.isAfter(ym.atEndOfMonth()); d = d.plusDays(1)) {
			porDia.add(doMes.getOrDefault(d, new TotalDoDia(d, 0, Dinheiro.ZERO)));
		}
		TotalDoDia melhor = doMes.values().stream().max(Comparator.comparing(TotalDoDia::total)
				.thenComparing(TotalDoDia::data, Comparator.reverseOrder())).orElse(null);
		BigDecimal recebido = Dinheiro.somar(crediario.recebidoPorDia(de, ate).stream().map(RecebidoNoDia::valor).toList());

		LocalDate deAnterior = de.minusMonths(1);
		LocalDate ateAnterior = mesmoDia(deAnterior, dias);
		LocalDate deAnoPassado = de.minusYears(1);
		LocalDate ateAnoPassado = mesmoDia(deAnoPassado, dias);
		List<TotalPorFormaDeVenda> porForma = ordenar(vendas.porForma(de, ate));

		return new MesDeVendas(ano, mes, parcial, de, ate, resumo.total(), resumo.quantidade(),
				Calculos.media(resumo.total(), resumo.quantidade()), doMes.size(), Calculos.media(resumo.total(), doMes.size()),
				melhor, recebido, porDia, porForma,
				comparar(resumo, deAnterior, ateAnterior, vendas.resumo(deAnterior, ateAnterior)),
				comparar(resumo, deAnoPassado, ateAnoPassado, vendas.resumo(deAnoPassado, ateAnoPassado)),
				compararFormas(porForma, vendas.porForma(deAnterior, ateAnterior), vendas.porForma(deAnoPassado, ateAnoPassado)));
	}

	/** Evolução mês a mês no ano (RF62), com o mês atual marcado como parcial. */
	public AnoDeVendas ano(int ano) {
		LocalDate hoje = LocalDate.now();
		Map<Integer, List<TotalDoDia>> porMes = vendas.porDia(LocalDate.of(ano, 1, 1), LocalDate.of(ano, 12, 31)).stream()
				.collect(Collectors.groupingBy(d -> d.data().getMonthValue()));
		List<MesNoAno> meses = new ArrayList<>();
		for (int m = 1; m <= 12; m++) {
			List<TotalDoDia> dias = porMes.getOrDefault(m, List.of());
			YearMonth ym = YearMonth.of(ano, m);
			meses.add(new MesNoAno(m, Dinheiro.somar(dias.stream().map(TotalDoDia::total).toList()),
					dias.stream().mapToLong(TotalDoDia::quantidade).sum(), ym.equals(YearMonth.from(hoje)),
					ym.isAfter(YearMonth.from(hoje))));
		}
		return new AnoDeVendas(ano, Dinheiro.somar(meses.stream().map(MesNoAno::total).toList()),
				meses.stream().mapToLong(MesNoAno::quantidade).sum(), meses);
	}

	/** O dia {@code dias} do mês de {@code inicio}, ou o último dia desse mês se ele for mais curto. */
	private static LocalDate mesmoDia(LocalDate inicio, int dias) {
		return inicio.withDayOfMonth(Math.min(dias, YearMonth.from(inicio).lengthOfMonth()));
	}

	private static Comparacao comparar(ResumoDeVendas atual, LocalDate de, LocalDate ate, ResumoDeVendas anterior) {
		return new Comparacao(de, ate, anterior.total(), anterior.quantidade(),
				Calculos.variacao(atual.total(), anterior.total()));
	}

	private static List<FormaComparada> compararFormas(List<TotalPorFormaDeVenda> atual, List<TotalPorFormaDeVenda> mesAnterior,
			List<TotalPorFormaDeVenda> anoAnterior) {
		Map<FormaDePagamento, BigDecimal> a = valores(atual);
		Map<FormaDePagamento, BigDecimal> m = valores(mesAnterior);
		Map<FormaDePagamento, BigDecimal> y = valores(anoAnterior);
		List<FormaComparada> lista = new ArrayList<>();
		for (FormaDePagamento forma : FormaDePagamento.values()) {
			lista.add(new FormaComparada(forma, a.get(forma), m.get(forma), Calculos.variacao(a.get(forma), m.get(forma)),
					y.get(forma), Calculos.variacao(a.get(forma), y.get(forma))));
		}
		return lista;
	}

	private static Map<FormaDePagamento, BigDecimal> valores(List<TotalPorFormaDeVenda> lista) {
		Map<FormaDePagamento, BigDecimal> mapa = new EnumMap<>(FormaDePagamento.class);
		for (FormaDePagamento forma : FormaDePagamento.values()) {
			mapa.put(forma, Dinheiro.ZERO);
		}
		lista.forEach(f -> mapa.put(f.forma(), f.valor()));
		return mapa;
	}

	/** Na ordem das formas de pagamento (dinheiro, débito, crédito, Pix, crediário). */
	static List<TotalPorFormaDeVenda> ordenar(List<TotalPorFormaDeVenda> lista) {
		return lista.stream().sorted(Comparator.comparing(TotalPorFormaDeVenda::forma)).toList();
	}

}
