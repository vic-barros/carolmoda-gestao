package br.com.carolmoda.shared.exception;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TratadorDeErrosTests.RotasDeTeste.class)
class TratadorDeErrosTests {

	/** Rotas que existem só nos testes, para provocar erros difíceis de reproduzir pela API real. */
	@RestController
	static class RotasDeTeste {

		@GetMapping("/api/teste/erro-inesperado")
		void erroInesperado() {
			throw new IllegalStateException("detalhe interno que não pode vazar");
		}

		@GetMapping("/api/teste/conflito")
		void conflito() {
			throw new DataIntegrityViolationException("duplicate key value violates unique constraint");
		}

	}

	@Autowired
	MockMvc mvc;

	@Test
	void erroInesperadoNaoExpoeDetalhes() throws Exception {
		mvc.perform(get("/api/teste/erro-inesperado").with(user("carol")))
				.andExpect(status().isInternalServerError())
				.andExpect(jsonPath("$.mensagem").value(TratadorDeErros.MENSAGEM_ERRO_INESPERADO));
	}

	@Test
	void conflitoNoBancoViraStatus409() throws Exception {
		mvc.perform(get("/api/teste/conflito").with(user("carol")))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.mensagem")
						.value("Não foi possível salvar: os dados conflitam com um registro já cadastrado."));
	}

	@Test
	void parametroComTipoErradoViraStatus400() throws Exception {
		mvc.perform(post("/api/usuarios/abc/desativar").with(user("carol")).with(csrf()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.mensagem").value("O valor \"abc\" não é válido para id."));
	}

	@Test
	void jsonMalFormadoViraStatus400() throws Exception {
		mvc.perform(post("/api/usuarios").with(user("carol")).with(csrf())
				.contentType(MediaType.APPLICATION_JSON).content("{ isto não é json"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.mensagem").value("Os dados enviados estão em um formato inválido."));
	}

	@Test
	void enderecoInexistenteViraStatus404() throws Exception {
		mvc.perform(get("/api/nao-existe").with(user("carol")))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.mensagem").value("Endereço não encontrado."));
	}

	@Test
	void metodoNaoPermitidoMantemStatus405() throws Exception {
		mvc.perform(delete("/api/usuarios").with(user("carol")).with(csrf()))
				.andExpect(status().isMethodNotAllowed())
				.andExpect(jsonPath("$.mensagem").value("Operação não permitida neste endereço."));
	}

	@Test
	void semLoginContinuaSendo401() throws Exception {
		mvc.perform(get("/api/teste/erro-inesperado"))
				.andExpect(status().isUnauthorized());
	}

}
