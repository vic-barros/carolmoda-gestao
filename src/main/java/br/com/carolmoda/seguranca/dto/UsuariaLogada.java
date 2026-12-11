package br.com.carolmoda.seguranca.dto;

/**
 * Dados da usuária logada, para os outros módulos registrarem quem fez cada operação.
 */
public record UsuariaLogada(Long id, String nome, String login) {
}
