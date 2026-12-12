package br.com.carolmoda.notificacoes.dto;

/**
 * Contador do topo das telas (RF40): parcelas vencidas, que vencem hoje e a vencer nos próximos dias.
 */
public record ContadorDeAvisos(int total, int vencidas, int vencemHoje, int aVencer) {
}
