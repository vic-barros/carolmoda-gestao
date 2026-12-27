package br.com.carolmoda;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.seguranca.service.UsuarioService;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base dos testes de API: sobe a aplicação no perfil de teste, desfaz os dados ao final
 * de cada teste e já deixa uma usuária logada em {@link #sessao}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public abstract class TesteDeApi {

	protected static final String LOGIN = "teste";
	protected static final String SENHA = "senha123";

	@Autowired
	protected MockMvc mvc;

	@Autowired
	protected UsuarioService usuarios;

	@Autowired
	protected RelogioDeTeste relogio;

	protected Long idUsuaria;
	protected MockHttpSession sessao;

	@BeforeEach
	void logar() throws Exception {
		idUsuaria = usuarios.criar("Usuária de Teste", LOGIN, SENHA).id();
		sessao = (MockHttpSession) mvc.perform(post("/api/auth/login").with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"login\":\"%s\",\"senha\":\"%s\"}".formatted(LOGIN, SENHA)))
				.andExpect(status().isOk())
				.andReturn().getRequest().getSession(false);
	}

	@AfterEach
	void relogioDeVolta() {
		relogio.voltarAoNormal();
	}

}
