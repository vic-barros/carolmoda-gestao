package br.com.carolmoda.vendas.model;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import br.com.carolmoda.caixa.dto.FormaDePagamento;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Parte do valor de uma venda paga numa forma de pagamento (RF12, RF13).
 *
 * <p>{@code parcelasCartao} só existe no crédito: é o parcelamento na maquineta, que para a loja continua
 * sendo venda à vista (RN03).
 */
@Embeddable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Pagamento {

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20, updatable = false)
	private FormaDePagamento forma;

	@Column(nullable = false, precision = 12, scale = 2, updatable = false)
	private BigDecimal valor;

	@Column(name = "parcelas_cartao", updatable = false)
	private Integer parcelasCartao;

	public Pagamento(FormaDePagamento forma, BigDecimal valor, Integer parcelasCartao) {
		this.forma = forma;
		this.valor = valor;
		this.parcelasCartao = parcelasCartao;
	}

}
