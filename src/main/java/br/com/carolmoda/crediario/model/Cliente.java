package br.com.carolmoda.crediario.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import br.com.carolmoda.shared.util.Texto;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Cliente da loja (RF45). CPF e telefone são guardados só com os dígitos.
 */
@Entity
@Table(name = "cliente")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Cliente {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	/** Lock otimista: muda a cada gravação; quem salva a partir de uma versão velha recebe 409. */
	@Version
	private long versao;

	@Column(nullable = false, length = 120)
	private String nome;

	@Column(name = "nome_busca", nullable = false, length = 120)
	private String nomeBusca;

	@Column(length = 11, unique = true)
	private String cpf;

	@Column(nullable = false, length = 11)
	private String telefone;

	@Column(length = 200)
	private String endereco;

	@Column(length = 500)
	private String observacoes;

	@Column(nullable = false)
	private boolean ativo = true;

	/** Ficha de família de que a cliente faz parte, se fizer. */
	@Column(name = "familia_id")
	private Long familiaId;

	@Column(name = "criado_em", nullable = false, updatable = false)
	private LocalDateTime criadoEm;

	@Column(name = "criado_por", nullable = false, updatable = false)
	private Long criadoPor;

	@Column(name = "atualizado_em")
	private LocalDateTime atualizadoEm;

	@Column(name = "atualizado_por")
	private Long atualizadoPor;

	public Cliente(DadosDaCliente dados, Long idUsuaria, LocalDateTime agora) {
		aplicar(dados);
		this.criadoEm = agora;
		this.criadoPor = idUsuaria;
	}

	public void atualizar(DadosDaCliente dados, Long idUsuaria, LocalDateTime agora) {
		aplicar(dados);
		registrarAlteracao(idUsuaria, agora);
	}

	public void inativar(Long idUsuaria, LocalDateTime agora) {
		this.ativo = false;
		registrarAlteracao(idUsuaria, agora);
	}

	public void reativar(Long idUsuaria, LocalDateTime agora) {
		this.ativo = true;
		registrarAlteracao(idUsuaria, agora);
	}

	public void entrarNaFamilia(Long familiaId, Long idUsuaria, LocalDateTime agora) {
		this.familiaId = familiaId;
		registrarAlteracao(idUsuaria, agora);
	}

	public void sairDaFamilia(Long idUsuaria, LocalDateTime agora) {
		this.familiaId = null;
		registrarAlteracao(idUsuaria, agora);
	}

	private void aplicar(DadosDaCliente dados) {
		this.nome = dados.nome().strip().replaceAll("\\s+", " ");
		this.nomeBusca = Texto.paraBusca(this.nome);
		this.cpf = dados.cpf();
		this.telefone = dados.telefone();
		this.endereco = dados.endereco();
		this.observacoes = dados.observacoes();
	}

	private void registrarAlteracao(Long idUsuaria, LocalDateTime agora) {
		this.atualizadoEm = agora;
		this.atualizadoPor = idUsuaria;
	}

	/** Dados já normalizados (CPF e telefone só com dígitos, vazios como null). */
	public record DadosDaCliente(String nome, String cpf, String telefone, String endereco, String observacoes) {
	}

}
