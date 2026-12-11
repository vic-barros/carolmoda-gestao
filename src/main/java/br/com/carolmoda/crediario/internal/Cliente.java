package br.com.carolmoda.crediario.internal;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import br.com.carolmoda.shared.Texto;

/**
 * Cliente da loja (RF45). CPF e telefone são guardados só com os dígitos.
 */
@Entity
@Table(name = "cliente")
public class Cliente {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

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

	@Column(name = "criado_em", nullable = false, updatable = false)
	private LocalDateTime criadoEm;

	@Column(name = "criado_por", nullable = false, updatable = false)
	private Long criadoPor;

	@Column(name = "atualizado_em")
	private LocalDateTime atualizadoEm;

	@Column(name = "atualizado_por")
	private Long atualizadoPor;

	protected Cliente() {
	}

	public Cliente(DadosDaCliente dados, Long idUsuaria) {
		aplicar(dados);
		this.criadoEm = LocalDateTime.now();
		this.criadoPor = idUsuaria;
	}

	public void atualizar(DadosDaCliente dados, Long idUsuaria) {
		aplicar(dados);
		registrarAlteracao(idUsuaria);
	}

	public void inativar(Long idUsuaria) {
		this.ativo = false;
		registrarAlteracao(idUsuaria);
	}

	public void reativar(Long idUsuaria) {
		this.ativo = true;
		registrarAlteracao(idUsuaria);
	}

	private void aplicar(DadosDaCliente dados) {
		this.nome = dados.nome().strip().replaceAll("\\s+", " ");
		this.nomeBusca = Texto.paraBusca(this.nome);
		this.cpf = dados.cpf();
		this.telefone = dados.telefone();
		this.endereco = dados.endereco();
		this.observacoes = dados.observacoes();
	}

	private void registrarAlteracao(Long idUsuaria) {
		this.atualizadoEm = LocalDateTime.now();
		this.atualizadoPor = idUsuaria;
	}

	/** Dados já normalizados (CPF e telefone só com dígitos, vazios como null). */
	public record DadosDaCliente(String nome, String cpf, String telefone, String endereco, String observacoes) {
	}

	public Long getId() {
		return id;
	}

	public String getNome() {
		return nome;
	}

	public String getCpf() {
		return cpf;
	}

	public String getTelefone() {
		return telefone;
	}

	public String getEndereco() {
		return endereco;
	}

	public String getObservacoes() {
		return observacoes;
	}

	public boolean isAtivo() {
		return ativo;
	}

	public LocalDateTime getCriadoEm() {
		return criadoEm;
	}

	public Long getCriadoPor() {
		return criadoPor;
	}

	public LocalDateTime getAtualizadoEm() {
		return atualizadoEm;
	}

	public Long getAtualizadoPor() {
		return atualizadoPor;
	}

}
