package br.com.carolmoda.crediario.dto;

import java.math.BigDecimal;

import br.com.carolmoda.caixa.dto.FormaDePagamento;

public record RecebidoPorForma(FormaDePagamento forma, long quantidade, BigDecimal valor) {
}
