package br.com.carolmoda.infra.dto;

import java.time.LocalDateTime;

/**
 * @param arquivo nome do arquivo gerado (sem a pasta); {@code null} quando falhou
 * @param erro    o que deu errado, quando {@code situacao} é FALHA
 */
public record BackupResumo(Long id, MotivoDoBackup motivo, String situacao, LocalDateTime iniciadoEm,
		LocalDateTime concluidoEm, String arquivo, Long tamanhoBytes, SituacaoDaCopia copiaNuvem, SituacaoDaCopia copiaHd,
		String erro, Long solicitadoPor) {
}
