package br.com.carolmoda.crediario.dto;

/**
 * Situação calculada de uma parcela. Ela passa a vencida no dia seguinte ao vencimento (RN16).
 */
public enum SituacaoDaParcela {
	PAGA, VENCIDA, VENCE_HOJE, A_VENCER, CANCELADA
}
