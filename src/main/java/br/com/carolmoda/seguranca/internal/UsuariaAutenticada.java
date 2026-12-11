package br.com.carolmoda.seguranca.internal;

import java.util.Collection;
import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * Usuária logada, guardada na sessão pelo Spring Security. Traz o id e o nome para
 * os outros módulos registrarem quem fez cada operação sem consultar o banco.
 */
public final class UsuariaAutenticada implements UserDetails {

	/** Perfil único: todas as usuárias são donas da loja. */
	public static final String PERFIL = "DONA";

	private final Long id;
	private final String nome;
	private final String login;
	private final String senhaHash;
	private final boolean ativo;

	public UsuariaAutenticada(Usuario usuario) {
		this.id = usuario.getId();
		this.nome = usuario.getNome();
		this.login = usuario.getLogin();
		this.senhaHash = usuario.getSenhaHash();
		this.ativo = usuario.isAtivo();
	}

	public Long getId() {
		return id;
	}

	public String getNome() {
		return nome;
	}

	@Override
	public String getUsername() {
		return login;
	}

	@Override
	public String getPassword() {
		return senhaHash;
	}

	@Override
	public boolean isEnabled() {
		return ativo;
	}

	@Override
	public Collection<? extends GrantedAuthority> getAuthorities() {
		return List.of(new SimpleGrantedAuthority("ROLE_" + PERFIL));
	}

}
