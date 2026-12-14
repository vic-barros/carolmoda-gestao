package br.com.carolmoda.vendas.dto;

import java.math.BigDecimal;

/**
 * Totais de um período: vendas concluídas e, à parte, as canceladas.
 */
public record ResumoDeVendas(long quantidade, BigDecimal total, long canceladas, BigDecimal totalCancelado) {
}
