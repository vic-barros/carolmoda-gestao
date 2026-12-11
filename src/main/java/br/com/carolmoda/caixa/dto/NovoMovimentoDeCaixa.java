package br.com.carolmoda.caixa.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record NovoMovimentoDeCaixa(
		@NotNull(message = "Informe o valor.")
		@Positive(message = "O valor precisa ser maior que zero.")
		@Digits(integer = 10, fraction = 2, message = "Use no máximo 2 casas decimais.") BigDecimal valor,
		@NotBlank(message = "Informe o motivo.") @Size(max = 200, message = "Use no máximo 200 caracteres.") String motivo) {
}
