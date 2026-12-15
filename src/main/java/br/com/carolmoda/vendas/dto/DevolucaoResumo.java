package br.com.carolmoda.vendas.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * @param clienteId       quem ficou com o crédito (destino CREDITO)
 * @param saldoDeCredito  crédito da cliente depois desta devolução (só na resposta da devolução em crédito)
 */
public record DevolucaoResumo(Long id, Long vendaId, BigDecimal valor, String motivo, DestinoDaDevolucao destino,
		Long clienteId, LocalDateTime registradaEm, Long registradaPor, BigDecimal saldoDeCredito) {
}
