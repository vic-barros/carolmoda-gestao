package br.com.carolmoda.caixa.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record AberturaDeCaixa(
		@NotNull(message = "Informe o troco inicial (pode ser zero).")
		@PositiveOrZero(message = "O troco inicial não pode ser negativo.")
		@Digits(integer = 10, fraction = 2, message = "Use no máximo 2 casas decimais.") BigDecimal trocoInicial) {
}
