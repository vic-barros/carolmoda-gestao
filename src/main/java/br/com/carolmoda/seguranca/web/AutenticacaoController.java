package br.com.carolmoda.seguranca.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.carolmoda.seguranca.UsuariaLogada;
import br.com.carolmoda.seguranca.UsuarioAtual;
import br.com.carolmoda.shared.web.ErroApi;

/**
 * Login e logout. O logout é feito pelo próprio Spring Security em POST /api/auth/logout.
 */
@RestController
@RequestMapping("/api/auth")
class AutenticacaoController {

	private final AuthenticationManager autenticador;
	private final SecurityContextRepository repositorioDoContexto;
	private final UsuarioAtual usuarioAtual;

	AutenticacaoController(AuthenticationManager autenticador, SecurityContextRepository repositorioDoContexto,
			UsuarioAtual usuarioAtual) {
		this.autenticador = autenticador;
		this.repositorioDoContexto = repositorioDoContexto;
		this.usuarioAtual = usuarioAtual;
	}

	record LoginRequisicao(@NotBlank(message = "Informe o login.") String login,
			@NotBlank(message = "Informe a senha.") String senha) {
	}

	/** O frontend chama antes do login para receber o cookie XSRF-TOKEN. */
	@GetMapping("/csrf")
	ResponseEntity<Void> csrf(CsrfToken token) {
		token.getToken();
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/login")
	ResponseEntity<?> login(@Valid @RequestBody LoginRequisicao requisicao, HttpServletRequest request,
			HttpServletResponse response) {
		Authentication autenticacao;
		try {
			autenticacao = autenticador.authenticate(
					UsernamePasswordAuthenticationToken.unauthenticated(requisicao.login(), requisicao.senha()));
		} catch (DisabledException e) {
			return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ErroApi.de("Este acesso está desativado."));
		} catch (AuthenticationException e) {
			return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ErroApi.de("Login ou senha inválidos."));
		}

		if (request.getSession(false) != null) {
			request.changeSessionId();
		}
		SecurityContext contexto = SecurityContextHolder.createEmptyContext();
		contexto.setAuthentication(autenticacao);
		SecurityContextHolder.setContext(contexto);
		repositorioDoContexto.saveContext(contexto, request, response);

		return ResponseEntity.ok(usuarioAtual.obter());
	}

	@GetMapping("/eu")
	UsuariaLogada eu() {
		return usuarioAtual.obter();
	}

}
