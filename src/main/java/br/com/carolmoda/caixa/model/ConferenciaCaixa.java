package br.com.carolmoda.caixa.model;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import br.com.carolmoda.caixa.dto.DestinoDoDinheiro;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Conferência de um destino no fechamento do caixa (RF29). Gravada uma vez e nunca alterada.
 */
@Entity
@Table(name = "conferencia_caixa")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ConferenciaCaixa {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "sessao_id", nullable = false, updatable = false)
	private Long sessaoId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 12, updatable = false)
	private DestinoDoDinheiro destino;

	@Column(nullable = false, precision = 12, scale = 2, updatable = false)
	private BigDecimal esperado;

	/** {@code null} quando o destino não foi conferido no fechamento. */
	@Column(precision = 12, scale = 2, updatable = false)
	private BigDecimal conferido;

	@Column(precision = 12, scale = 2, updatable = false)
	private BigDecimal diferenca;

	public ConferenciaCaixa(Long sessaoId, DestinoDoDinheiro destino, BigDecimal esperado, BigDecimal conferido) {
		this.sessaoId = sessaoId;
		this.destino = destino;
		this.esperado = esperado;
		this.conferido = conferido;
		this.diferenca = conferido == null ? null : conferido.subtract(esperado);
	}

	/** Sem conferência não há diferença a explicar. */
	public boolean bate() {
		return diferenca == null || diferenca.signum() == 0;
	}

}
