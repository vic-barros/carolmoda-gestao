package br.com.carolmoda.vendas.dto;

import java.math.BigDecimal;

public record TotalPorUsuaria(Long idUsuaria, long quantidade, BigDecimal total) {
}
