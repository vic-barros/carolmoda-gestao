package br.com.carolmoda.infra.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import br.com.carolmoda.infra.dto.MotivoDoBackup;
import br.com.carolmoda.infra.dto.SituacaoDaCopia;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Uma execução do backup, gravada ao terminar. Nunca é alterada. */
@Entity
@Table(name = "backup_realizado")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BackupRealizado {

	public static final String SUCESSO = "SUCESSO";
	public static final String FALHA = "FALHA";

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20, updatable = false)
	private MotivoDoBackup motivo;

	@Column(nullable = false, length = 10, updatable = false)
	private String situacao;

	@Column(name = "iniciado_em", nullable = false, updatable = false)
	private LocalDateTime iniciadoEm;

	@Column(name = "concluido_em", nullable = false, updatable = false)
	private LocalDateTime concluidoEm;

	@Column(length = 200, updatable = false)
	private String arquivo;

	@Column(name = "tamanho_bytes", updatable = false)
	private Long tamanhoBytes;

	@Enumerated(EnumType.STRING)
	@Column(name = "copia_nuvem", nullable = false, length = 20, updatable = false)
	private SituacaoDaCopia copiaNuvem;

	@Enumerated(EnumType.STRING)
	@Column(name = "copia_hd", nullable = false, length = 20, updatable = false)
	private SituacaoDaCopia copiaHd;

	@Column(length = 1000, updatable = false)
	private String erro;

	@Column(name = "solicitado_por", updatable = false)
	private Long solicitadoPor;

	public static BackupRealizado sucesso(MotivoDoBackup motivo, LocalDateTime inicio, String arquivo, long tamanho,
			SituacaoDaCopia nuvem, SituacaoDaCopia hd, Long solicitadoPor, LocalDateTime fim) {
		BackupRealizado b = novo(motivo, inicio, solicitadoPor, fim);
		b.situacao = SUCESSO;
		b.arquivo = arquivo;
		b.tamanhoBytes = tamanho;
		b.copiaNuvem = nuvem;
		b.copiaHd = hd;
		return b;
	}

	public static BackupRealizado falha(MotivoDoBackup motivo, LocalDateTime inicio, String erro, Long solicitadoPor,
			LocalDateTime fim) {
		BackupRealizado b = novo(motivo, inicio, solicitadoPor, fim);
		b.situacao = FALHA;
		b.erro = erro.length() > 1000 ? erro.substring(0, 1000) : erro;
		b.copiaNuvem = SituacaoDaCopia.FALHOU;
		b.copiaHd = SituacaoDaCopia.FALHOU;
		return b;
	}

	private static BackupRealizado novo(MotivoDoBackup motivo, LocalDateTime inicio, Long solicitadoPor,
			LocalDateTime fim) {
		BackupRealizado b = new BackupRealizado();
		b.motivo = motivo;
		b.iniciadoEm = inicio;
		b.concluidoEm = fim;
		b.solicitadoPor = solicitadoPor;
		return b;
	}

}
