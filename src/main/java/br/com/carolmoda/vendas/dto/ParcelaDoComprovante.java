package br.com.carolmoda.vendas.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ParcelaDoComprovante(int numero, int totalDeParcelas, LocalDate vencimento, BigDecimal valor) {
}
