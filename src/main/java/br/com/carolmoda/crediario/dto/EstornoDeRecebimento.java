package br.com.carolmoda.crediario.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EstornoDeRecebimento(
		@NotBlank(message = "Informe o motivo do estorno.")
		@Size(max = 200, message = "Use no máximo 200 caracteres.") String motivo) {
}
