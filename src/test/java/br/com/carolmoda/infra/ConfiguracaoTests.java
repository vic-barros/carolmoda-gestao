package br.com.carolmoda.infra;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import br.com.carolmoda.TesteDeApi;
import br.com.carolmoda.shared.exception.ConflitoDeEdicaoException;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ConfiguracaoTests extends TesteDeApi {

	static final String COMPLETA = """
			{"nomeDaLoja": "By Carol", "razaoSocial": "Carol Moda LTDA", "cnpj": "12.345.678/0001-90",
			 "endereco": "Rua Itabaiana, 100 - Centro", "telefone": "(79) 3211-0000", "chavePix": "12345678000190",
			 "diasDeAntecedencia": 5, "textoLembreteAVencer": "Oi {nome}, vence {vencimento}",
			 "textoLembreteVencida": "Oi {nome}, venceu {vencimento}", "rodapeDoComprovante": "Trocas em até 7 dias"}""";

	ResultActions salvar(String json) throws Exception {
		return mvc.perform(put("/api/configuracoes").session(sessao).with(csrf())
				.contentType(MediaType.APPLICATION_JSON).content(json));
	}

	/** Acrescenta a versão no fim do JSON (os textos de lembrete também têm chaves, como {nome}). */
	static String comVersao(String json, long versao) {
		return json.substring(0, json.lastIndexOf('}')) + ", \"versao\": " + versao + "}";
	}

	@Test
	void vemComValoresPadrao() throws Exception {
		mvc.perform(get("/api/configuracoes").session(sessao))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.nomeDaLoja").value("Carol Moda"))
				.andExpect(jsonPath("$.diasDeAntecedencia").value(3))
				.andExpect(jsonPath("$.textoLembreteAVencer").value(
						"Olá, {nome}! Aqui é da {loja}. Passando para lembrar que sua parcela de {valor} vence em {vencimento}. Obrigada!"));
	}

	@Test
	void salvaENormaliza() throws Exception {
		salvar(COMPLETA)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.nomeDaLoja").value("By Carol"))
				.andExpect(jsonPath("$.cnpj").value("12345678000190"))
				.andExpect(jsonPath("$.telefone").value("7932110000"))
				.andExpect(jsonPath("$.diasDeAntecedencia").value(5))
				.andExpect(jsonPath("$.atualizadaPor").value(idUsuaria));
		mvc.perform(get("/api/configuracoes").session(sessao))
				.andExpect(jsonPath("$.rodapeDoComprovante").value("Trocas em até 7 dias"));
	}

	@Test
	void duasTelasDeConfiguracaoNaoApagamUmaAOutra() throws Exception {
		salvar(comVersao(COMPLETA, 0)).andExpect(status().isOk()).andExpect(jsonPath("$.versao").value(1));
		salvar(comVersao(COMPLETA.replace("By Carol", "Outra"), 0))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.mensagem").value(ConflitoDeEdicaoException.MENSAGEM));
		mvc.perform(get("/api/configuracoes").session(sessao)).andExpect(jsonPath("$.nomeDaLoja").value("By Carol"));
	}

	@Test
	void validaOsCampos() throws Exception {
		salvar(COMPLETA.replace("12.345.678/0001-90", "123"))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("O CNPJ precisa ter 14 dígitos."));
		salvar(COMPLETA.replace("\"diasDeAntecedencia\": 5", "\"diasDeAntecedencia\": 30"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.campos.diasDeAntecedencia").value("Use de 0 a 15 dias."));
		salvar(COMPLETA.replace("\"By Carol\"", "\"  \""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.campos.nomeDaLoja").value("Informe o nome da loja."));
	}

}
