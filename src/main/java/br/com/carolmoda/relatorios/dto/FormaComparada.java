package br.com.carolmoda.relatorios.dto;

import java.math.BigDecimal;

import br.com.carolmoda.caixa.dto.FormaDePagamento;

public record FormaComparada(FormaDePagamento forma, BigDecimal atual, BigDecimal mesAnterior,
		BigDecimal variacaoMesAnterior, BigDecimal anoAnterior, BigDecimal variacaoAnoAnterior) {
}
