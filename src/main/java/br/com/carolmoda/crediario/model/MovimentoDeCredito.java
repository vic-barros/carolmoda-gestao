package br.com.carolmoda.crediario.model;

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
 * Uma linha do extrato do crédito da cliente (RF51, RN15). Entradas são positivas e usos negativos;
 * o saldo é a soma. Nunca é editada nem apagada: para desfazer, entra uma linha no sentido contrário.
 */
@Entity
@Table(name = "credito_cliente")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MovimentoDeCredito {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "cliente_id", nullable = false, updatable = false)
	private Long clienteId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30, updatable = false)
	private TipoDeCredito tipo;

	@Column(nullable = false, updatable = false)
	private BigDecimal valor;

	@Column(name = "devolucao_id", updatable = false)
	private Long devolucaoId;

	@Column(name = "venda_id", updatable = false)
	private Long vendaId;

	@Column(name = "recebimento_id", updatable = false)
	private Long recebimentoId;

	@Column(name = "registrado_em", nullable = false, updatable = false)
	private LocalDateTime registradoEm;

	@Column(name = "registrado_por", nullable = false, updatable = false)
	private Long registradoPor;

	/** @param valor positivo para entrada, negativo para uso */
	public MovimentoDeCredito(Long clienteId, TipoDeCredito tipo, BigDecimal valor, Long devolucaoId, Long vendaId,
			Long recebimentoId, Long registradoPor, LocalDateTime agora) {
		this.clienteId = clienteId;
		this.tipo = tipo;
		this.valor = valor;
		this.devolucaoId = devolucaoId;
		this.vendaId = vendaId;
		this.recebimentoId = recebimentoId;
		this.registradoEm = agora;
		this.registradoPor = registradoPor;
	}

}
