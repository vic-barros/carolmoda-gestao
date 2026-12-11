package br.com.carolmoda.seguranca.internal;

import java.time.LocalDateTime;
import java.util.Locale;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Usuária com acesso ao sistema. Todas são donas da loja e têm acesso total;
 * o login individual existe para registrar quem fez cada operação.
 */
@Entity
@Table(name = "usuario")
public class Usuario {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 100)
	private String nome;

	@Column(nullable = false, length = 50, unique = true)
	private String login;

	@Column(name = "senha_hash", nullable = false, length = 100)
	private String senhaHash;

	@Column(nullable = false)
	private boolean ativo = true;

	@Column(name = "criado_em", nullable = false, updatable = false)
	private LocalDateTime criadoEm;

	protected Usuario() {
	}

	public Usuario(String nome, String login, String senhaHash) {
		this.nome = nome.strip();
		this.login = normalizarLogin(login);
		this.senhaHash = senhaHash;
		this.criadoEm = LocalDateTime.now();
	}

	/** Logins são guardados sem espaços nas pontas e em minúsculas, para "Carol" e "carol" serem a mesma pessoa. */
	public static String normalizarLogin(String login) {
		return login.strip().toLowerCase(Locale.ROOT);
	}

	public void alterarSenha(String novaSenhaHash) {
		this.senhaHash = novaSenhaHash;
	}

	public void desativar() {
		this.ativo = false;
	}

	public void ativar() {
		this.ativo = true;
	}

	public Long getId() {
		return id;
	}

	public String getNome() {
		return nome;
	}

	public String getLogin() {
		return login;
	}

	public String getSenhaHash() {
		return senhaHash;
	}

	public boolean isAtivo() {
		return ativo;
	}

	public LocalDateTime getCriadoEm() {
		return criadoEm;
	}

}
