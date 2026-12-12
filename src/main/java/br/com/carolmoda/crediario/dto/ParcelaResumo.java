package br.com.carolmoda.crediario.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * @param pago         soma dos abatimentos nesta parcela
 * @param saldo        valor − pago
 * @param diasDeAtraso dias desde o vencimento, só quando a parcela está vencida (senão 0)
 */
public record ParcelaResumo(Long id, int numero, LocalDate vencimento, BigDecimal valor, BigDecimal pago,
		BigDecimal saldo, SituacaoDaParcela situacao, long diasDeAtraso) {
}
