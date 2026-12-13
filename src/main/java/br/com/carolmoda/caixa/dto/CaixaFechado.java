package br.com.carolmoda.caixa.dto;

import java.time.LocalDateTime;

/**
 * Evento publicado quando o caixa é fechado (RF29). Outros módulos reagem sem que o caixa os conheça:
 * o backup, por exemplo, roda logo depois.
 */
public record CaixaFechado(Long sessaoId, LocalDateTime fechadoEm) {
}
