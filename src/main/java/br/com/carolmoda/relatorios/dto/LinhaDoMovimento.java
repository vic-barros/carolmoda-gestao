package br.com.carolmoda.relatorios.dto;

import java.math.BigDecimal;

import br.com.carolmoda.caixa.dto.DestinoDoDinheiro;
import br.com.carolmoda.caixa.dto.FormaDePagamento;

/**
 * @param tipo  VENDA, RECEBIMENTO_CREDIARIO, SUPRIMENTO, SANGRIA, ESTORNO_DE_RECEBIMENTO ou DEVOLUCAO
 * @param forma {@code null} em sangria e suprimento (sempre dinheiro da gaveta)
 */
public record LinhaDoMovimento(String tipo, String descricao, FormaDePagamento forma, DestinoDoDinheiro destino,
		long quantidade, BigDecimal valor) {
}
