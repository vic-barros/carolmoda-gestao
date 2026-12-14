package br.com.carolmoda.infra;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** As telas do React são servidas pelo Spring. Nos testes, um index.html de mentira faz o papel do build. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TelasTests {

	@Autowired
	MockMvc mvc;

	@Test
	void enderecosDeTelaRecebemOIndexSemLogin() throws Exception {
		for (String tela : new String[] { "/caixa", "/clientes/12", "/clientes/12/receber", "/login" }) {
			mvc.perform(get(tela))
					.andExpect(status().isOk())
					.andExpect(content().string(containsString("telas-do-react")));
		}
	}

	@Test
	void raizEncaminhaParaOIndex() throws Exception {
		// Na raiz quem responde é a página de boas-vindas do Spring, que encaminha (forward) para o index.html.
		mvc.perform(get("/")).andExpect(status().isOk()).andExpect(forwardedUrl("index.html"));
	}

	@Test
	void arquivoQueNaoExisteDa404() throws Exception {
		mvc.perform(get("/assets/nao-existe.js")).andExpect(status().isNotFound());
	}

	@Test
	void apiContinuaProtegidaEComOsProprios404() throws Exception {
		mvc.perform(get("/api/clientes")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/auth/csrf")).andExpect(status().isNoContent());
	}

}
