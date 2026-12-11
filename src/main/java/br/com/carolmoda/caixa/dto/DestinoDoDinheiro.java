package br.com.carolmoda.caixa.dto;

/**
 * Onde o dinheiro de um pagamento vai parar. Cada destino é conferido num lugar diferente no fechamento (RF29).
 */
public enum DestinoDoDinheiro {
	/** Dinheiro em espécie na gaveta, contado no fechamento. */
	GAVETA,
	/** Débito, crédito e Pix pela maquineta, conferidos no relatório da maquineta. */
	MAQUINETA,
	/** Pix direto na conta do CNPJ, conferido no extrato do banco. */
	CONTA_CNPJ
}
