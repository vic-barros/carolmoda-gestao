package br.com.carolmoda.caixa.dto;

/**
 * Formas de pagamento aceitas na loja (RF12). Cada forma tem um destino fixo (RN02): o Pix tem dois,
 * por isso aparece como duas formas.
 * <p>
 * Crediário e cartão de troca entram junto com os seus módulos.
 */
public enum FormaDePagamento {

	DINHEIRO(DestinoDoDinheiro.GAVETA),
	DEBITO(DestinoDoDinheiro.MAQUINETA),
	/** Crédito à vista ou parcelado na maquineta: para a loja é venda à vista (RN03). */
	CREDITO(DestinoDoDinheiro.MAQUINETA),
	PIX_MAQUINETA(DestinoDoDinheiro.MAQUINETA),
	PIX_CNPJ(DestinoDoDinheiro.CONTA_CNPJ);

	private final DestinoDoDinheiro destino;

	FormaDePagamento(DestinoDoDinheiro destino) {
		this.destino = destino;
	}

	public DestinoDoDinheiro destino() {
		return destino;
	}

}
