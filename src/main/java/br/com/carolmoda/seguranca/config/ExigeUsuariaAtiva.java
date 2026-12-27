package br.com.carolmoda.seguranca.config;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import br.com.carolmoda.seguranca.service.UsuarioService;
import lombok.RequiredArgsConstructor;

/**
 * A cada requisição, confere se a usuária logada continua ativa. Desativada por outra dona, a sessão dela termina na
 * hora (a próxima tela pede login), e não só quando expirar, até 12 horas depois. No computador da loja, que é de
 * todas, isso corta o acesso de quem saiu sem depender de alguém lembrar de sair do navegador.
 */
@RequiredArgsConstructor
class ExigeUsuariaAtiva extends OncePerRequestFilter {

	private final UsuarioService usuarios;

	@Override
	protected void doFilterInternal(HttpServletRequest requisicao, HttpServletResponse resposta, FilterChain cadeia)
			throws ServletException, IOException {
		Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
		if (autenticacao != null && autenticacao.getPrincipal() instanceof UsuariaAutenticada usuaria
				&& !usuarios.estaAtiva(usuaria.getId())) {
			SecurityContextHolder.clearContext();
			HttpSession sessao = requisicao.getSession(false);
			if (sessao != null) {
				sessao.invalidate();
			}
		}
		cadeia.doFilter(requisicao, resposta);
	}

}
