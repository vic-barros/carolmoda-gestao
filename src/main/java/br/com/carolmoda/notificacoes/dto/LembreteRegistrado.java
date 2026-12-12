package br.com.carolmoda.notificacoes.dto;

import java.time.LocalDateTime;

public record LembreteRegistrado(Long parcelaId, LocalDateTime enviadoEm, Long enviadoPor) {
}
