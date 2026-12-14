package br.com.carolmoda.crediario.dto;

import java.math.BigDecimal;

/**
 * @param faixa A_VENCER (inclui as que vencem hoje), ATE_30_DIAS, DE_31_A_60_DIAS ou MAIS_DE_60_DIAS
 */
public record FaixaDeAtraso(String faixa, String descricao, long parcelas, BigDecimal valor) {
}
