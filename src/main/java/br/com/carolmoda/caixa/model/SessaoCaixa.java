package br.com.carolmoda.caixa.model;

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

	@Column(name = "observacao_fechamento", length = 500)
	private String observacaoFechamento;

	public SessaoCaixa(BigDecimal trocoInicial, Long idUsuaria, LocalDateTime agora) {
		this.situacao = Situacao.ABERTA;
		this.trocoInicial = trocoInicial;
		this.abertaEm = agora;
		this.abertaPor = idUsuaria;
	}

	public boolean estaAberta() {
		return situacao == Situacao.ABERTA;
	}

	/** Fecha a sessão (RF29). A partir daqui nada mais entra nela (RF30, RN10). */
	public void fechar(Long idUsuaria, String observacao, LocalDateTime agora) {
		if (!estaAberta()) {
			throw new IllegalStateException("Sessão de caixa já fechada: " + id);
		}
		this.situacao = Situacao.FECHADA;
		this.fechadaEm = agora;
		this.fechadaPor = idUsuaria;
		this.observacaoFechamento = observacao;
	}

}
