package br.com.carolmoda.caixa.model;

/** Movimentos manuais de dinheiro na gaveta (RF26). */
public enum TipoDeMovimento {
	/** Retirada de dinheiro da gaveta (ex.: levar ao banco, pagar um fornecedor). */
	SANGRIA,
	/** Reforço de dinheiro na gaveta (ex.: mais troco). */
	SUPRIMENTO
}
