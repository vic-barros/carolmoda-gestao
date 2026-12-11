package br.com.carolmoda.caixa.internal;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import br.com.carolmoda.caixa.TipoDeMovimento;

/**
 * Sangria ou suprimento de dinheiro na gaveta. Imutável: não há setters nem métodos de alteração.
 */
@Entity
@Table(name = "movimento_caixa")
public class MovimentoCaixa {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "sessao_id", nullable = false, updatable = false)
	private Long sessaoId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 12, updatable = false)
	private TipoDeMovimento tipo;

	@Column(nullable = false, precision = 12, scale = 2, updatable = false)
	private BigDecimal valor;

	@Column(nullable = false, length = 200, updatable = false)
	private String motivo;

	@Column(name = "registrado_em", nullable = false, updatable = false)
	private LocalDateTime registradoEm;

	@Column(name = "registrado_por", nullable = false, updatable = false)
	private Long registradoPor;

	protected MovimentoCaixa() {
	}

	public MovimentoCaixa(Long sessaoId, TipoDeMovimento tipo, BigDecimal valor, String motivo, Long idUsuaria) {
		this.sessaoId = sessaoId;
		this.tipo = tipo;
		this.valor = valor;
		this.motivo = motivo.strip();
		this.registradoEm = LocalDateTime.now();
		this.registradoPor = idUsuaria;
	}

	/** Efeito no dinheiro da gaveta: suprimento soma, sangria subtrai. */
	public BigDecimal efeitoNaGaveta() {
		return tipo == TipoDeMovimento.SUPRIMENTO ? valor : valor.negate();
	}

	public Long getId() {
		return id;
	}

	public Long getSessaoId() {
		return sessaoId;
	}

	public TipoDeMovimento getTipo() {
		return tipo;
	}

	public BigDecimal getValor() {
		return valor;
	}

	public String getMotivo() {
		return motivo;
	}

	public LocalDateTime getRegistradoEm() {
		return registradoEm;
	}

	public Long getRegistradoPor() {
		return registradoPor;
	}

}
