package br.com.carolmoda.crediario.dto;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * @param nome     ex.: "Família Santos"
 * @param clientes clientes que já entram na ficha (opcional; dá para incluir depois)
 */
public record NovaFamilia(
		@NotBlank(message = "Informe o nome da família.")
		@Size(max = 100, message = "Use no máximo 100 caracteres.") String nome,
		List<@NotNull Long> clientes) {
}
