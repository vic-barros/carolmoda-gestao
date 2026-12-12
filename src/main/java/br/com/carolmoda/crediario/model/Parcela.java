package br.com.carolmoda.crediario.model;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Parcela de uma conta do crediário. Valor e vencimento nunca mudam; sem juros nem multa (RN13).
 */
@Entity
@Table(name = "parcela")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Parcela {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "conta_id", updatable = false)
	private ContaCrediario conta;

	@Column(nullable = false, updatable = false)
	private int numero;

	@Column(nullable = false, updatable = false)
	private LocalDate vencimento;

	@Column(nullable = false, precision = 12, scale = 2, updatable = false)
	private BigDecimal valor;

	Parcela(ContaCrediario conta, int numero, LocalDate vencimento, BigDecimal valor) {
		this.conta = conta;
		this.numero = numero;
		this.vencimento = vencimento;
		this.valor = valor;
	}

}
