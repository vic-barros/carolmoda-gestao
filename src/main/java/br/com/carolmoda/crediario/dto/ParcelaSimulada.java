package br.com.carolmoda.crediario.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ParcelaSimulada(int numero, LocalDate vencimento, BigDecimal valor) {
}
