package br.com.carolmoda.seguranca.dto;

import java.time.LocalDateTime;

public record UsuarioResumo(Long id, String nome, String login, boolean ativo, LocalDateTime criadoEm) {
}
