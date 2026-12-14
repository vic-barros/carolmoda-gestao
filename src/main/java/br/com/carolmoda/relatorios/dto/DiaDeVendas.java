package br.com.carolmoda.relatorios.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import br.com.carolmoda.vendas.dto.TotalPorFormaDeVenda;
import br.com.carolmoda.vendas.dto.VendasDoDia;

/**
 * Tela inicial: como foi o dia (RF58).
 *
 * @param ticketMedio       total ÷ quantidade; {@code null} sem vendas
 * @param semanaAnterior    o mesmo dia da semana anterior
 * @param vendas            a lista das vendas do dia, inclusive as canceladas
 */
public record DiaDeVendas(LocalDate data, BigDecimal totalVendido, long quantidade, BigDecimal ticketMedio,
		BigDecimal recebidoCrediario, long pagamentosDeCrediario, List<TotalPorFormaDeVenda> porForma,
		Comparacao semanaAnterior, VendasDoDia vendas) {
}
