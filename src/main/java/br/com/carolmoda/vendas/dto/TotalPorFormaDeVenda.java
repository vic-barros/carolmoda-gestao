package br.com.carolmoda.vendas.dto;

import java.math.BigDecimal;

import br.com.carolmoda.caixa.dto.FormaDePagamento;

/**
 * @param quantidade em quantas vendas a forma apareceu (uma venda com duas formas conta nas duas)
 */
public record TotalPorFormaDeVenda(FormaDePagamento forma, long quantidade, BigDecimal valor) {
}
