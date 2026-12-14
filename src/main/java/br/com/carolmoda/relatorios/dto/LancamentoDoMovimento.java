package br.com.carolmoda.relatorios.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import br.com.carolmoda.caixa.dto.FormaDePagamento;

/**
 * Uma linha da lista detalhada do movimento: cada pagamento de uma venda, cada pagamento de crediário,
 * estorno, sangria e suprimento.
 *
 * @param tipo       ex.: "Venda nº 12", "Pagamento de crediário", "Sangria"
 * @param detalhe    cliente, descrição da venda ou motivo
 * @param forma      {@code null} em sangria e suprimento (dinheiro da gaveta)
 * @param entrada    dinheiro que entrou; {@code null} quando não entrou
 * @param saida      dinheiro que saiu; {@code null} quando não saiu
 * @param aPrazo     parte da venda que ficou no crediário (não entra no caixa)
 * @param observacao ex.: "Venda cancelada às 16:40 — não conta", "Estornado depois"
 */
public record LancamentoDoMovimento(LocalDateTime em, String tipo, String detalhe, FormaDePagamento forma,
		BigDecimal entrada, BigDecimal saida, BigDecimal aPrazo, String por, String observacao) {
}
