package br.com.carolmoda.relatorios.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * O mesmo indicador num período anterior.
 *
 * @param variacaoPercentual (atual − anterior) ÷ anterior × 100, com uma casa; {@code null} quando o anterior é zero
 */
public record Comparacao(LocalDate de, LocalDate ate, BigDecimal total, long quantidade, BigDecimal variacaoPercentual) {
}
