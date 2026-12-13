package br.com.carolmoda.infra.dto;

public enum MotivoDoBackup {
	/** Logo depois que o caixa é fechado. */
	FECHAMENTO_DO_CAIXA,
	/** Ao iniciar o sistema, se o último backup com sucesso tiver mais de um dia (o computador fica desligado à noite). */
	INICIALIZACAO,
	/** Pelo botão "Fazer backup agora" das Configurações. */
	MANUAL
}
