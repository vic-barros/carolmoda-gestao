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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Um dia de trabalho do caixa, do troco inicial até o fechamento.
 */
@Entity
@Table(name = "sessao_caixa")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SessaoCaixa {

	public enum Situacao {
		ABERTA, FECHADA
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private Situacao situacao;

	@Column(name = "troco_inicial", nullable = false, precision = 12, scale = 2)
	private BigDecimal trocoInicial;

	@Column(name = "aberta_em", nullable = false, updatable = false)
	private LocalDateTime abertaEm;

	@Column(name = "aberta_por", nullable = false, updatable = false)
	private Long abertaPor;

	@Column(name = "fechada_em")
	private LocalDateTime fechadaEm;

	@Column(name = "fechada_por")
	private Long fechadaPor;

	public SessaoCaixa(BigDecimal trocoInicial, Long idUsuaria) {
		this.situacao = Situacao.ABERTA;
		this.trocoInicial = trocoInicial;
		this.abertaEm = LocalDateTime.now();
		this.abertaPor = idUsuaria;
	}

	public boolean estaAberta() {
		return situacao == Situacao.ABERTA;
	}

}
