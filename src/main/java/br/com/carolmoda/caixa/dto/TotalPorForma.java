package br.com.carolmoda.caixa.dto;

import java.math.BigDecimal;

public record TotalPorForma(FormaDePagamento forma, DestinoDoDinheiro destino, BigDecimal valor) {
}
