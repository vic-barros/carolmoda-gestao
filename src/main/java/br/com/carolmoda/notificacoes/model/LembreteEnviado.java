package br.com.carolmoda.notificacoes.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Lembrete de uma parcela aberto no WhatsApp por uma usuária (RF43). */
@Entity
@Table(name = "lembrete_enviado")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LembreteEnviado {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "parcela_id", nullable = false, updatable = false)
	private Long parcelaId;

	@Column(name = "enviado_em", nullable = false, updatable = false)
	private LocalDateTime enviadoEm;

	@Column(name = "enviado_por", nullable = false, updatable = false)
	private Long enviadoPor;

	public LembreteEnviado(Long parcelaId, Long idUsuaria, LocalDateTime agora) {
		this.parcelaId = parcelaId;
		this.enviadoEm = agora;
		this.enviadoPor = idUsuaria;
	}

}
