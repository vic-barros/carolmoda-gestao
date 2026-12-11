package br.com.carolmoda.seguranca.dto;

import jakarta.validation.constraints.NotBlank;

public record RedefinicaoDeSenha(@NotBlank(message = "Informe a nova senha.") String novaSenha) {
}
