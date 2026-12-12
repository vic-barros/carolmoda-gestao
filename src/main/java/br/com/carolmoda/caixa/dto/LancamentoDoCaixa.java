package br.com.carolmoda.caixa.dto;

import java.math.BigDecimal;

/**
 * Total de uma forma de pagamento, de um tipo de lançamento, numa sessão de caixa.
 * Os outros módulos informam esses totais ao caixa por meio de
 * {@link br.com.carolmoda.caixa.service.FonteDeLancamentos}.
 */
public record LancamentoDoCaixa(TipoDeLancamento tipo, FormaDePagamento forma, BigDecimal valor) {
}
