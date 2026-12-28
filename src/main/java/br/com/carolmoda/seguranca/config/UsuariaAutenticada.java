package br.com.carolmoda.seguranca.config;

import java.util.Collection;
import java.util.List;

import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import br.com.carolmoda.seguranca.model.Usuario;
import lombok.Getter;

/**
 * Usuária logada, guardada na sessão pelo Spring Security. Traz o id e o nome para
 * os outros módulos registrarem quem fez cada operação sem consultar o banco.
 * <p>
 * O hash da senha só existe durante o login: logo depois de conferir, o Spring Security chama
 * {@link #eraseCredentials()} e a sessão fica sem ele. Quem precisa conferir a senha (troca de senha) lê do banco.
 */
@Getter
public final class UsuariaAutenticada implements UserDetails, CredentialsContainer {

	/** Perfil único: todas as usuárias são donas da loja. */
	public static final String PERFIL = "DONA";

	private final Long id;
	private final String nome;
	private final String login;
	private String senhaHash;
	private final boolean ativo;

	public UsuariaAutenticada(Usuario usuario) {
		this.id = usuario.getId();
		this.nome = usuario.getNome();
		this.login = usuario.getLogin();
		this.senhaHash = usuario.getSenhaHash();
		this.ativo = usuario.isAtivo();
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
	public void eraseCredentials() {
		senhaHash = null;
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
