package br.com.carolmoda.vendas.model;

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

import br.com.carolmoda.vendas.dto.DestinoDaDevolucao;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Devolução de uma venda (RF15). Nunca é editada nem apagada. */
@Entity
@Table(name = "devolucao")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Devolucao {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "venda_id", nullable = false, updatable = false)
	private Long vendaId;

	@Column(nullable = false, updatable = false)
	private BigDecimal valor;

	@Column(nullable = false, length = 200, updatable = false)
	private String motivo;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10, updatable = false)
	private DestinoDaDevolucao destino;

	@Column(name = "cliente_id", updatable = false)
	private Long clienteId;

	@Column(name = "sessao_caixa_id", updatable = false)
	private Long sessaoCaixaId;

	@Column(name = "registrada_em", nullable = false, updatable = false)
	private LocalDateTime registradaEm;

	@Column(name = "registrada_por", nullable = false, updatable = false)
	private Long registradaPor;

	public static Devolucao emDinheiro(Long vendaId, BigDecimal valor, String motivo, Long sessaoCaixaId, Long idUsuaria,
			LocalDateTime agora) {
		return new Devolucao(vendaId, valor, motivo, DestinoDaDevolucao.DINHEIRO, null, sessaoCaixaId, idUsuaria, agora);
	}

	public static Devolucao emCredito(Long vendaId, BigDecimal valor, String motivo, Long clienteId, Long idUsuaria,
			LocalDateTime agora) {
		return new Devolucao(vendaId, valor, motivo, DestinoDaDevolucao.CREDITO, clienteId, null, idUsuaria, agora);
	}

	private Devolucao(Long vendaId, BigDecimal valor, String motivo, DestinoDaDevolucao destino, Long clienteId,
			Long sessaoCaixaId, Long idUsuaria, LocalDateTime agora) {
		this.vendaId = vendaId;
		this.valor = valor;
		this.motivo = motivo;
		this.destino = destino;
		this.clienteId = clienteId;
		this.sessaoCaixaId = sessaoCaixaId;
		this.registradaEm = agora;
		this.registradaPor = idUsuaria;
	}

}
