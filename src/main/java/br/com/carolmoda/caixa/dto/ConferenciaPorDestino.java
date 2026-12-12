package br.com.carolmoda.caixa.dto;

import java.math.BigDecimal;

/**
 * Esperado × conferido de um destino (RF29).
 *
 * @param conferido valor informado no fechamento; {@code null} enquanto o caixa está aberto
 * @param diferenca conferido − esperado (negativo quando falta dinheiro); {@code null} enquanto o caixa está aberto
 */
public record ConferenciaPorDestino(DestinoDoDinheiro destino, BigDecimal esperado, BigDecimal conferido,
		BigDecimal diferenca) {
}
