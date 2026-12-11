package br.com.carolmoda.seguranca.config;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.seguranca.model.Usuario;
import br.com.carolmoda.seguranca.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;

/**
 * Busca a usuária pelo login para o Spring Security conferir a senha.
 */
@Service
@RequiredArgsConstructor
class CarregadorDeUsuarias implements UserDetailsService {

	private final UsuarioRepository usuarios;

	@Override
	@Transactional(readOnly = true)
	public UserDetails loadUserByUsername(String login) {
		return usuarios.findByLogin(Usuario.normalizarLogin(login))
				.map(UsuariaAutenticada::new)
				.orElseThrow(() -> new UsernameNotFoundException("Usuária não encontrada"));
	}

}
