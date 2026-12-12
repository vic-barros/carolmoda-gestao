package br.com.carolmoda.vendas.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CancelamentoDeVenda(
		@NotBlank(message = "Informe o motivo do cancelamento.")
		@Size(max = 200, message = "Use no máximo 200 caracteres.") String motivo) {
}
