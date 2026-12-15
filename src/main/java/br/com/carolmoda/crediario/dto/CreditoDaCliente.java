package br.com.carolmoda.crediario.dto;

import java.math.BigDecimal;
import java.util.List;

/** Crédito da cliente na loja (RF51, RN15): o saldo e o extrato, do mais novo para o mais antigo. */
public record CreditoDaCliente(Long clienteId, BigDecimal saldo, List<MovimentoDoCredito> movimentos) {
}
