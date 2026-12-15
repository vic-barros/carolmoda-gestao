package br.com.carolmoda.caixa.dto;

/**
 * Formas de pagamento aceitas na loja (RF12). Cada forma tem um destino fixo (RN02): o Pix tem dois,
 * por isso aparece como duas formas.
 * <p>
 * O crediário e o crédito da cliente são as exceções: não entra dinheiro no dia, por isso eles não têm destino.
 */
public enum FormaDePagamento {

	DINHEIRO(DestinoDoDinheiro.GAVETA, "Dinheiro"),
	DEBITO(DestinoDoDinheiro.MAQUINETA, "Débito"),
	/** Crédito à vista ou parcelado na maquineta: para a loja é venda à vista (RN03). */
	CREDITO(DestinoDoDinheiro.MAQUINETA, "Crédito"),
	PIX_MAQUINETA(DestinoDoDinheiro.MAQUINETA, "Pix na maquineta"),
	PIX_CNPJ(DestinoDoDinheiro.CONTA_CNPJ, "Pix no CNPJ"),
	/** Venda a prazo (RF18): vira uma conta do crediário e não entra em nenhum destino no dia. */
	CREDIARIO(null, "Crediário"),
	/** Crédito que a cliente tem na loja por causa de uma devolução (RF51, RN15): já foi pago antes. */
	CREDITO_DA_CLIENTE(null, "Crédito da cliente");

	private final DestinoDoDinheiro destino;
	private final String descricao;

	FormaDePagamento(DestinoDoDinheiro destino, String descricao) {
		this.destino = destino;
		this.descricao = descricao;
	}

	/** Nome para mostrar à usuária e à cliente (comprovante, recibo, WhatsApp). */
	public String descricao() {
		return descricao;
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
