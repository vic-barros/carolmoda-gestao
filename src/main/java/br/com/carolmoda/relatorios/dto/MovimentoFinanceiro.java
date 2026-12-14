package br.com.carolmoda.relatorios.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Movimento financeiro do período (RF32): todo o dinheiro que entrou e saiu, por tipo, forma e destino.
 *
 * @param vendidoNoCrediario vendas a prazo do período; não é dinheiro que entrou, por isso fica fora das entradas
 */
public record MovimentoFinanceiro(LocalDate de, LocalDate ate, List<LinhaDoMovimento> entradas,
		List<LinhaDoMovimento> saidas, BigDecimal totalEntradas, BigDecimal totalSaidas, BigDecimal saldo,
		List<TotalNoDestino> porDestino, BigDecimal vendidoNoCrediario) {
}
