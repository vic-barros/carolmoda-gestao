package br.com.carolmoda.seguranca.internal;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Busca a usuária pelo login para o Spring Security conferir a senha.
 */
@Service
class CarregadorDeUsuarias implements UserDetailsService {

	private final UsuarioRepository usuarios;

	CarregadorDeUsuarias(UsuarioRepository usuarios) {
		this.usuarios = usuarios;
	}

	@Override
	@Transactional(readOnly = true)
	public UserDetails loadUserByUsername(String login) {
		return usuarios.findByLogin(Usuario.normalizarLogin(login))
				.map(UsuariaAutenticada::new)
				.orElseThrow(() -> new UsernameNotFoundException("Usuária não encontrada"));
	}

}
