package br.com.carolmoda.caixa.dto;

/**
 * Origem de um valor lançado no caixa, para o fechamento separar os totais por tipo (RF28).
 */
public enum TipoDeLancamento {
	/** Venda, em qualquer forma (inclusive no crediário, que não entra em nenhum destino). */
	VENDA,
	/** Pagamento de parcela do crediário: entra no caixa, mas não é venda (RN04). */
	RECEBIMENTO_CREDIARIO,
	/** Devolução de venda paga em dinheiro: sai da gaveta (valor negativo). */
	DEVOLUCAO
}
