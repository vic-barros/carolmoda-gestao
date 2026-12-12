package br.com.carolmoda.crediario.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Extrato da cliente no crediário (RF21).
 *
 * @param saldoDevedor soma do que falta pagar em todas as contas abertas
 * @param totalVencido parte do saldo que já venceu
 */
public record ExtratoDaCliente(ClienteResumo cliente, BigDecimal saldoDevedor, BigDecimal totalVencido,
		List<ContaResumo> contas, List<RecebimentoResumo> recebimentos) {
}
