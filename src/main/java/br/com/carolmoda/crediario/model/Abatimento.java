package br.com.carolmoda.crediario.model;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Parte de um recebimento que foi para uma parcela. */
@Embeddable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Abatimento {

	@Column(name = "parcela_id", nullable = false, updatable = false)
	private Long parcelaId;

	@Column(nullable = false, precision = 12, scale = 2, updatable = false)
	private BigDecimal valor;

	public Abatimento(Long parcelaId, BigDecimal valor) {
		this.parcelaId = parcelaId;
		this.valor = valor;
	}

}
