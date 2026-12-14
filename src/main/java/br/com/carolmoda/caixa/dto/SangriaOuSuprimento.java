package br.com.carolmoda.caixa.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Uma sangria ou um suprimento, como sai na lista do movimento (exportação). */
public record SangriaOuSuprimento(LocalDateTime registradoEm, boolean sangria, BigDecimal valor, String motivo,
		Long registradoPor) {
}
