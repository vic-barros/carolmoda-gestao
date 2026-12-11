package br.com.carolmoda.seguranca.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record NovaUsuaria(
		@NotBlank(message = "Informe o nome.") @Size(max = 100, message = "Use no máximo 100 caracteres.") String nome,
		@NotBlank(message = "Informe o login.") @Size(max = 50, message = "Use no máximo 50 caracteres.") String login,
		@NotBlank(message = "Informe a senha.") String senha) {
}
