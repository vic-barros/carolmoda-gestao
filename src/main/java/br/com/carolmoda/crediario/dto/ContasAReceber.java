package br.com.carolmoda.crediario.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Contas a receber do crediário (RF33), na data informada.
 *
 * @param clientesDevendo quantas clientes têm saldo
 * @param faixas          a vencer e vencido por tempo de atraso, sempre as quatro, mesmo zeradas
 */
public record ContasAReceber(LocalDate data, BigDecimal totalEmAberto, BigDecimal vencido, BigDecimal aVencer,
		long parcelas, long clientesDevendo, List<FaixaDeAtraso> faixas) {
}
