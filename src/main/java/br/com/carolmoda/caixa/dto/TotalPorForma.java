package br.com.carolmoda.caixa.dto;

import java.math.BigDecimal;

/**
 * Total de uma forma de pagamento na sessão (RF28).
 *
 * @param vendas       parte que veio de vendas
 * @param recebimentos parte que veio de pagamentos de parcelas do crediário
 * @param valor        vendas + recebimentos
 */
public record TotalPorForma(FormaDePagamento forma, DestinoDoDinheiro destino, BigDecimal vendas,
		BigDecimal recebimentos, BigDecimal valor) {
}
