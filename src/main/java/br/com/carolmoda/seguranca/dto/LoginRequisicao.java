package br.com.carolmoda.seguranca.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginRequisicao(@NotBlank(message = "Informe o login.") String login,
		@NotBlank(message = "Informe a senha.") String senha) {
}
