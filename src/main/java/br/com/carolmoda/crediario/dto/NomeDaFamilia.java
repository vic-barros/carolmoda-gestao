package br.com.carolmoda.crediario.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record NomeDaFamilia(
		@NotBlank(message = "Informe o nome da família.")
		@Size(max = 100, message = "Use no máximo 100 caracteres.") String nome) {
}
