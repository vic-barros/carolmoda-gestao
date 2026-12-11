package br.com.carolmoda.caixa;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

import br.com.carolmoda.TesteDeApi;
import br.com.carolmoda.caixa.service.CaixaService;
import br.com.carolmoda.shared.exception.RegraDeNegocioException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CaixaTests extends TesteDeApi {

	@Autowired
	CaixaService caixa;

	@Autowired
	JdbcTemplate jdbc;

	ResultActions enviar(String rota, String json) throws Exception {
		return mvc.perform(post("/api/caixa/" + rota).session(sessao).with(csrf())
				.contentType(MediaType.APPLICATION_JSON).content(json));
	}

	@Test
	void caixaFechadoResponde204() throws Exception {
		mvc.perform(get("/api/caixa/atual").session(sessao)).andExpect(status().isNoContent());
	}

	@Test
	void abreComTrocoInicial() throws Exception {
		enviar("abrir", "{\"trocoInicial\": 150.00}")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.situacao").value("ABERTA"))
				.andExpect(jsonPath("$.trocoInicial").value(150.00))
				.andExpect(jsonPath("$.dinheiroEsperadoNaGaveta").value(150.00))
				.andExpect(jsonPath("$.abertaPor").value(idUsuaria));

		mvc.perform(get("/api/caixa/atual").session(sessao))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.trocoInicial").value(150.00));
	}

	@Test
	void trocoInicialPodeSerZero() throws Exception {
		enviar("abrir", "{\"trocoInicial\": 0}").andExpect(status().isCreated());
	}

	@Test
	void naoAbreDuasVezes() throws Exception {
		enviar("abrir", "{\"trocoInicial\": 100}").andExpect(status().isCreated());
		enviar("abrir", "{\"trocoInicial\": 50}")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("O caixa já está aberto."));
	}

	@Test
	void validaValores() throws Exception {
		enviar("abrir", "{\"trocoInicial\": -10}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.campos.trocoInicial").value("O troco inicial não pode ser negativo."));
		enviar("abrir", "{\"trocoInicial\": 10.555}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.campos.trocoInicial").value("Use no máximo 2 casas decimais."));
		enviar("abrir", "{}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.campos.trocoInicial").value("Informe o troco inicial (pode ser zero)."));
	}

	@Test
	void sangriaESuprimentoAtualizamODinheiroEsperado() throws Exception {
		enviar("abrir", "{\"trocoInicial\": 100.00}").andExpect(status().isCreated());

		enviar("suprimento", "{\"valor\": 50.00, \"motivo\": \"Mais troco\"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalSuprimentos").value(50.00))
				.andExpect(jsonPath("$.dinheiroEsperadoNaGaveta").value(150.00));

		enviar("sangria", "{\"valor\": 30.50, \"motivo\": \"Pagamento do motoboy\"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalSangrias").value(30.50))
				.andExpect(jsonPath("$.dinheiroEsperadoNaGaveta").value(119.50))
				.andExpect(jsonPath("$.movimentos.length()").value(2))
				.andExpect(jsonPath("$.movimentos[0].tipo").value("SUPRIMENTO"))
				.andExpect(jsonPath("$.movimentos[1].tipo").value("SANGRIA"))
				.andExpect(jsonPath("$.movimentos[1].motivo").value("Pagamento do motoboy"))
				.andExpect(jsonPath("$.movimentos[1].registradoPor").value(idUsuaria));
	}

	@Test
	void movimentoExigeCaixaAberto() throws Exception {
		enviar("sangria", "{\"valor\": 10, \"motivo\": \"Teste\"}")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("O caixa está fechado. Abra o caixa para continuar."));
	}

	@Test
	void movimentoExigeValorPositivoEMotivo() throws Exception {
		enviar("abrir", "{\"trocoInicial\": 100}").andExpect(status().isCreated());
		enviar("sangria", "{\"valor\": 0, \"motivo\": \"\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.campos.valor").value("O valor precisa ser maior que zero."))
				.andExpect(jsonPath("$.campos.motivo").value("Informe o motivo."));
	}

	@Test
	void outrosModulosSoLancamComCaixaAberto() throws Exception {
		org.assertj.core.api.Assertions.assertThatThrownBy(() -> caixa.exigirSessaoAberta())
				.isInstanceOf(RegraDeNegocioException.class);

		enviar("abrir", "{\"trocoInicial\": 100}").andExpect(status().isCreated());
		Long idAberta = jdbc.queryForObject("select id from sessao_caixa where situacao = 'ABERTA'", Long.class);
		assertThat(caixa.exigirSessaoAberta()).isEqualTo(idAberta);
	}

	@Test
	void bancoImpedeDuasSessoesAbertas() {
		jdbc.update("insert into sessao_caixa (situacao, troco_inicial, aberta_em, aberta_por) "
				+ "values ('ABERTA', 0, now(), ?)", idUsuaria);
		org.assertj.core.api.Assertions.assertThatThrownBy(() -> jdbc.update(
				"insert into sessao_caixa (situacao, troco_inicial, aberta_em, aberta_por) "
						+ "values ('ABERTA', 0, now(), ?)", idUsuaria))
				.isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
	}

}
