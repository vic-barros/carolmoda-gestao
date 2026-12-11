package br.com.carolmoda.seguranca;

import java.time.LocalDateTime;

public record UsuarioResumo(Long id, String nome, String login, boolean ativo, LocalDateTime criadoEm) {
}
