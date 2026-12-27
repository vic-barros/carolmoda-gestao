package br.com.carolmoda.seguranca.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.context.SecurityContextRepository;

import br.com.carolmoda.seguranca.service.UsuarioService;

/**
 * Login por sessão (cookie), pensado para o frontend React servido pela própria aplicação.
 *
 * <ul>
 * <li>Rotas {@code /api/**} exigem login, exceto as de autenticação. Sem login, respondem 401
 * (sem redirecionar para página nenhuma).</li>
 * <li>CSRF no padrão SPA: o token vai no cookie {@code XSRF-TOKEN} e o frontend o devolve
 * no cabeçalho {@code X-XSRF-TOKEN}.</li>
 * <li>Senhas com BCrypt.</li>
 * <li>Usuária desativada perde a sessão na próxima requisição ({@link ExigeUsuariaAtiva}).</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
class ConfiguracaoSeguranca {

	@Bean
	SecurityFilterChain filtroDeSeguranca(HttpSecurity http, UsuarioService usuarios) throws Exception {
		http
				.csrf(csrf -> csrf.spa())
				.addFilterAfter(new ExigeUsuariaAtiva(usuarios), SecurityContextHolderFilter.class)
				.authorizeHttpRequests(rotas -> rotas
						.requestMatchers("/api/auth/login", "/api/auth/csrf").permitAll()
						.requestMatchers("/actuator/health", "/actuator/info").permitAll()
						.requestMatchers("/api/**").authenticated()
						.anyRequest().permitAll())
				.exceptionHandling(erros -> erros
						.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
				.formLogin(form -> form.disable())
				.httpBasic(basic -> basic.disable())
				.logout(logout -> logout
						.logoutUrl("/api/auth/logout")
						.logoutSuccessHandler((requisicao, resposta, autenticacao) ->
								resposta.setStatus(HttpStatus.NO_CONTENT.value())));
		return http.build();
	}

	@Bean
	PasswordEncoder codificadorDeSenha() {
		return new BCryptPasswordEncoder();
	}

	@Bean
	AuthenticationManager gerenciadorDeAutenticacao(UserDetailsService usuarias, PasswordEncoder codificador) {
		DaoAuthenticationProvider provedor = new DaoAuthenticationProvider(usuarias);
		provedor.setPasswordEncoder(codificador);
		return new ProviderManager(provedor);
	}

	@Bean
	SecurityContextRepository repositorioDoContexto() {
		return new HttpSessionSecurityContextRepository();
	}

}
