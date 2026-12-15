package br.com.carolmoda.crediario.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Uma linha do extrato do crédito da cliente.
 *
 * @param tipo      DEVOLUCAO, USO_EM_VENDA, USO_EM_PAGAMENTO, VENDA_CANCELADA ou PAGAMENTO_ESTORNADO
 * @param descricao texto para a usuária, ex.: "Devolução da venda nº 12"
 * @param valor     positivo quando entrou crédito, negativo quando foi usado
 */
public record MovimentoDoCredito(Long id, LocalDateTime em, String tipo, String descricao, BigDecimal valor,
		Long vendaId, Long recebimentoId, Long registradoPor) {
}
