package br.com.carolmoda.relatorios.dto;

import java.math.BigDecimal;

public record VendasDaUsuaria(Long idUsuaria, String nome, long quantidade, BigDecimal total) {
}
