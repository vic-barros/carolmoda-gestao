package br.com.carolmoda.relatorios.dto;

import java.math.BigDecimal;

import br.com.carolmoda.caixa.dto.DestinoDoDinheiro;

public record TotalNoDestino(DestinoDoDinheiro destino, BigDecimal entradas, BigDecimal saidas, BigDecimal saldo) {
}
