package br.com.carolmoda.infra.dto;

public enum SituacaoDaCopia {
	OK,
	/** A pasta não foi configurada. */
	NAO_CONFIGURADA,
	/** A pasta não está acessível agora (HD externo desligado, Google Drive fechado). */
	PASTA_INDISPONIVEL,
	FALHOU
}
