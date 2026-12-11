package br.com.carolmoda.seguranca.service;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import br.com.carolmoda.seguranca.config.UsuariaAutenticada;
import br.com.carolmoda.seguranca.dto.UsuariaLogada;

/**
 * Ponto de acesso, para qualquer módulo, à usuária que está usando o sistema.
 *
 * <pre>
 * Long quemFez = usuarioAtual.obter().id();
 * </pre>
 */
@Component
public class UsuarioAtual {

	public UsuariaLogada obter() {
		Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
		if (autenticacao == null || !(autenticacao.getPrincipal() instanceof UsuariaAutenticada usuaria)) {
			throw new IllegalStateException("Nenhuma usuária logada nesta requisição.");
		}
		return new UsuariaLogada(usuaria.getId(), usuaria.getNome(), usuaria.getUsername());
	}

}
