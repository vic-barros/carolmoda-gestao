package br.com.carolmoda.relatorios.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import br.com.carolmoda.vendas.dto.TotalDoDia;
import br.com.carolmoda.vendas.dto.TotalPorFormaDeVenda;

/**
 * Visão do mês (RF59–RF61).
 *
 * @param parcial               o mês ainda não acabou: os totais vão até hoje ({@code ate})
 * @param porDia                todos os dias do mês, com zero onde não houve venda (para o calendário e o gráfico)
 * @param mediaPorDiaComVenda   total ÷ dias que tiveram venda; {@code null} sem vendas
 * @param melhorDia             {@code null} sem vendas
 * @param mesAnterior           mesmo período (dias 1 a N) no mês anterior
 * @param mesmoMesAnoAnterior   mesmo período no mesmo mês do ano anterior
 * @param formasComparadas      cada forma de pagamento no mês, no mês anterior e no ano anterior
 */
public record MesDeVendas(int ano, int mes, boolean parcial, LocalDate de, LocalDate ate, BigDecimal total,
		long quantidade, BigDecimal ticketMedio, int diasComVenda, BigDecimal mediaPorDiaComVenda, TotalDoDia melhorDia,
		BigDecimal recebidoCrediario, List<TotalDoDia> porDia, List<TotalPorFormaDeVenda> porForma,
		Comparacao mesAnterior, Comparacao mesmoMesAnoAnterior, List<FormaComparada> formasComparadas) {
}
