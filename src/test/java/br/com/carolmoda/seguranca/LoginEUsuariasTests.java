package br.com.carolmoda.seguranca;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.seguranca.config.UsuariaAutenticada;
import br.com.carolmoda.seguranca.service.UsuarioService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class LoginEUsuariasTests {

	@Autowired
	MockMvc mvc;

	@Autowired
	UsuarioService usuarios;

	Long idCarol;

	@BeforeEach
	void cadastraUsuaria() {
		idCarol = usuarios.criar("Carol", "Carol", "senha123").id();
	}

	MockHttpSession logar(String login, String senha) throws Exception {
		return (MockHttpSession) mvc.perform(post("/api/auth/login").with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"login\":\"%s\",\"senha\":\"%s\"}".formatted(login, senha)))
				.andExpect(status().isOk())
				.andReturn().getRequest().getSession(false);
	}

	@Test
	void loginCorretoAbreSessaoEIdentificaAUsuaria() throws Exception {
		MockHttpSession sessao = logar("carol", "senha123");

		mvc.perform(get("/api/auth/eu").session(sessao))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.nome").value("Carol"))
				.andExpect(jsonPath("$.login").value("carol"));
	}

	@Test
	void loginIgnoraMaiusculasEEspacos() throws Exception {
		logar("  CAROL ", "senha123");
	}

	@Test
	void senhaErradaRecusaComMensagem() throws Exception {
		mvc.perform(post("/api/auth/login").with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"login\":\"carol\",\"senha\":\"errada\"}"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.mensagem").value("Login ou senha inválidos."));
	}

	@Test
	void usuariaDesativadaNaoEntra() throws Exception {
		Long idAna = usuarios.criar("Ana", "ana", "senha456").id();
		usuarios.desativar(idAna, idCarol);

		mvc.perform(post("/api/auth/login").with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"login\":\"ana\",\"senha\":\"senha456\"}"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.mensagem").value("Este acesso está desativado."));
	}

	@Test
	void usuariaDesativadaPerdeASessaoNaHora() throws Exception {
		Long idAna = usuarios.criar("Ana", "ana", "senha456").id();
		MockHttpSession sessaoDaAna = logar("ana", "senha456");
		MockHttpSession sessaoDaCarol = logar("carol", "senha123");
		mvc.perform(get("/api/auth/eu").session(sessaoDaAna)).andExpect(status().isOk());

		mvc.perform(post("/api/usuarios/{id}/desativar", idAna).session(sessaoDaCarol).with(csrf()))
				.andExpect(status().isNoContent());

		// a próxima tela da Ana já pede login, sem esperar a sessão expirar
		mvc.perform(get("/api/auth/eu").session(sessaoDaAna)).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/auth/eu").session(sessaoDaCarol)).andExpect(status().isOk());
	}

	@Test
	void sessaoNaoGuardaOHashDaSenha() throws Exception {
		MockHttpSession sessao = logar("carol", "senha123");

		SecurityContext contexto = (SecurityContext) sessao
				.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
		UsuariaAutenticada usuaria = (UsuariaAutenticada) contexto.getAuthentication().getPrincipal();
		assertThat(usuaria.getId()).isNotNull();
		assertThat(usuaria.getPassword()).isNull();
		assertThat(contexto.getAuthentication().getCredentials()).isNull();

		// o login seguinte lê a senha do banco de novo, e a troca de senha confere com o banco
		mvc.perform(get("/api/auth/eu").session(sessao)).andExpect(status().isOk());
		logar("carol", "senha123");
	}

	@Test
	void apiSemLoginResponde401() throws Exception {
		mvc.perform(get("/api/usuarios")).andExpect(status().isUnauthorized());
	}

	@Test
	void healthEhPublico() throws Exception {
		mvc.perform(get("/actuator/health")).andExpect(status().isOk());
	}

	@Test
	void cadastraOutraUsuaria() throws Exception {
		MockHttpSession sessao = logar("carol", "senha123");

		mvc.perform(post("/api/usuarios").session(sessao).with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"nome\":\"Ana Paula\",\"login\":\"ana\",\"senha\":\"senha456\"}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.login").value("ana"))
				.andExpect(jsonPath("$.ativo").value(true));

		mvc.perform(get("/api/usuarios").session(sessao))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[*].login", hasItem("ana")));
	}

	@Test
	void naoAceitaLoginRepetido() throws Exception {
		MockHttpSession sessao = logar("carol", "senha123");

		mvc.perform(post("/api/usuarios").session(sessao).with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"nome\":\"Outra Carol\",\"login\":\"CAROL\",\"senha\":\"senha789\"}"))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Já existe uma usuária com o login \"carol\"."));
	}

	@Test
	void validaCamposObrigatorios() throws Exception {
		MockHttpSession sessao = logar("carol", "senha123");

		mvc.perform(post("/api/usuarios").session(sessao).with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"nome\":\"\",\"login\":\"ana\",\"senha\":\"senha456\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.campos.nome").value("Informe o nome."));
	}

	@Test
	void senhaCurtaEhRecusada() throws Exception {
		MockHttpSession sessao = logar("carol", "senha123");

		mvc.perform(post("/api/usuarios").session(sessao).with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"nome\":\"Ana\",\"login\":\"ana\",\"senha\":\"123\"}"))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("A senha precisa ter pelo menos 6 caracteres."));
	}

	@Test
	void naoPodeDesativarASiMesma() throws Exception {
		MockHttpSession sessao = logar("carol", "senha123");

		mvc.perform(post("/api/usuarios/{id}/desativar", idCarol).session(sessao).with(csrf()))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Você não pode desativar o seu próprio acesso."));
	}

	@Test
	void trocaAPropriaSenhaConferindoAAtual() throws Exception {
		MockHttpSession sessao = logar("carol", "senha123");

		mvc.perform(put("/api/usuarios/minha-senha").session(sessao).with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"senhaAtual\":\"errada\",\"novaSenha\":\"novasenha1\"}"))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("A senha atual não confere."));

		mvc.perform(put("/api/usuarios/minha-senha").session(sessao).with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"senhaAtual\":\"senha123\",\"novaSenha\":\"novasenha1\"}"))
				.andExpect(status().isNoContent());

		logar("carol", "novasenha1");
	}

	@Test
	void postSemTokenCsrfEhBloqueado() throws Exception {
		MockHttpSession sessao = logar("carol", "senha123");

		mvc.perform(post("/api/usuarios").session(sessao)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"nome\":\"Ana\",\"login\":\"ana\",\"senha\":\"senha456\"}"))
				.andExpect(status().isForbidden());
	}

	@Test
	void logoutEncerraASessao() throws Exception {
		MockHttpSession sessao = logar("carol", "senha123");

		mvc.perform(post("/api/auth/logout").session(sessao).with(csrf()))
				.andExpect(status().isNoContent());

		mvc.perform(get("/api/auth/eu").session(sessao)).andExpect(status().isUnauthorized());
	}

}
