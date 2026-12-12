package br.com.carolmoda.crediario.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Parcela não paga, com os dados da cliente, para as listas de vencidas e a vencer (RF22).
 */
public record ParcelaEmAberto(Long parcelaId, Long contaId, Long clienteId, String nomeDaCliente, String telefone,
		int numero, int totalDeParcelas, LocalDate vencimento, BigDecimal valor, BigDecimal saldo,
		SituacaoDaParcela situacao, long diasDeAtraso) {
}
