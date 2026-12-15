package br.com.carolmoda.vendas.dto;

/** Para onde vai o valor devolvido: a usuária escolhe a cada devolução. */
public enum DestinoDaDevolucao {
	/** Sai da gaveta do caixa aberto. */
	DINHEIRO,
	/** Vira crédito no cadastro da cliente (RF51, RN15). */
	CREDITO
}
