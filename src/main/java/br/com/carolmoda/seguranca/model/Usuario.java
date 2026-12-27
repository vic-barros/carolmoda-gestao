package br.com.carolmoda.seguranca.model;

import java.time.LocalDateTime;
import java.util.Locale;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Usuária com acesso ao sistema. Todas são donas da loja e têm acesso total;
 * o login individual existe para registrar quem fez cada operação.
 */
@Entity
@Table(name = "usuario")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Usuario {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	/** Lock otimista: muda a cada gravação; quem salva a partir de uma versão velha recebe 409. */
	@Version
	private long versao;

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

	public Usuario(String nome, String login, String senhaHash, LocalDateTime agora) {
		this.nome = nome.strip();
		this.login = normalizarLogin(login);
		this.senhaHash = senhaHash;
		this.criadoEm = agora;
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

}
