package br.com.carolmoda.vendas.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Vendas concluídas de um dia (canceladas não contam). */
public record TotalDoDia(LocalDate data, long quantidade, BigDecimal total) {
}
