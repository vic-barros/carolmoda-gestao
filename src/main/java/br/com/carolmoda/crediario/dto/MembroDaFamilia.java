package br.com.carolmoda.crediario.dto;

import java.math.BigDecimal;

/**
 * Uma pessoa da ficha de família, com o que ela deve (a dívida é de cada uma).
 */
public record MembroDaFamilia(ClienteResumo cliente, BigDecimal saldoDevedor, BigDecimal totalVencido) {
}
