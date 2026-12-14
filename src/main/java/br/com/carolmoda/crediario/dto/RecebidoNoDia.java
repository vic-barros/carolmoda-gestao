package br.com.carolmoda.crediario.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RecebidoNoDia(LocalDate data, long quantidade, BigDecimal valor) {
}
