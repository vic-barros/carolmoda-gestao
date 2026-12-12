package br.com.carolmoda.caixa.dto;

/**
 * Formas de pagamento aceitas na loja (RF12). Cada forma tem um destino fixo (RN02): o Pix tem dois,
 * por isso aparece como duas formas.
 * <p>
 * O crediário é a exceção: a venda acontece, mas o dinheiro só entra quando as parcelas forem pagas,
 * por isso ele não tem destino. O cartão de troca entra junto com a devolução.
 */
public enum FormaDePagamento {

	DINHEIRO(DestinoDoDinheiro.GAVETA),
	DEBITO(DestinoDoDinheiro.MAQUINETA),
	/** Crédito à vista ou parcelado na maquineta: para a loja é venda à vista (RN03). */
	CREDITO(DestinoDoDinheiro.MAQUINETA),
	PIX_MAQUINETA(DestinoDoDinheiro.MAQUINETA),
	PIX_CNPJ(DestinoDoDinheiro.CONTA_CNPJ),
	/** Venda a prazo (RF18): vira uma conta do crediário e não entra em nenhum destino no dia. */
	CREDIARIO(null);

	private final DestinoDoDinheiro destino;

	FormaDePagamento(DestinoDoDinheiro destino) {
		this.destino = destino;
	}

	/** Destino do dinheiro; {@code null} no crediário, que não entra no caixa no dia da venda. */
	public DestinoDoDinheiro destino() {
		return destino;
	}

	/** Indica se o valor entra fisicamente no caixa no dia (dinheiro, maquineta ou conta). */
	public boolean entraNoCaixa() {
		return destino != null;
	}

}
