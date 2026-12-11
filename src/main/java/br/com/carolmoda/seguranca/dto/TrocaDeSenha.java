package br.com.carolmoda.seguranca.dto;

import jakarta.validation.constraints.NotBlank;

public record TrocaDeSenha(@NotBlank(message = "Informe a senha atual.") String senhaAtual,
		@NotBlank(message = "Informe a nova senha.") String novaSenha) {
}
