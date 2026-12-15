package br.com.carolmoda.crediario.model;

/** De onde veio ou para onde foi cada valor do crédito da cliente. */
public enum TipoDeCredito {
	/** Devolução de venda que virou crédito (entra). */
	DEVOLUCAO,
	/** Crédito usado para pagar uma venda (sai). */
	USO_EM_VENDA,
	/** Crédito usado para pagar parcelas do crediário (sai). */
	USO_EM_PAGAMENTO,
	/** A venda paga com crédito foi cancelada: o crédito volta (entra). */
	VENDA_CANCELADA,
	/** O pagamento de parcelas feito com crédito foi estornado: o crédito volta (entra). */
	PAGAMENTO_ESTORNADO
}
