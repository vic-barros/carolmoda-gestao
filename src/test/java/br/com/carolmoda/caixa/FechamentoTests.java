package br.com.carolmoda.caixa;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import br.com.carolmoda.TesteDeApi;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FechamentoTests extends TesteDeApi {

	ResultActions enviar(String rota, String json) throws Exception {
		return mvc.perform(post(rota).session(sessao).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json));
	}

	long abrirCaixa(String troco) throws Exception {
		String corpo = enviar("/api/caixa/abrir", "{\"trocoInicial\": %s}".formatted(troco))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		return Long.parseLong(corpo.replaceAll("^\\{\"id\":(\\d+).*$", "$1"));
	}

	void vender(String forma, String valor) throws Exception {
		enviar("/api/vendas", "{\"valorTotal\": %s, \"pagamentos\": [{\"forma\": \"%s\", \"valor\": %s}]}"
				.formatted(valor, forma, valor)).andExpect(status().isCreated());
	}

	/** Troco 100; vendas em todas as formas; suprimento 20; sangria 10; uma venda cancelada. */
	void montarDia() throws Exception {
		abrirCaixa("100");
		vender("DINHEIRO", "50");
		vender("DEBITO", "80");
		vender("CREDITO", "120");
		vender("PIX_MAQUINETA", "30");
		vender("PIX_CNPJ", "40");
		String corpo = enviar("/api/vendas", """
				{"valorTotal": 15, "pagamentos": [{"forma": "DINHEIRO", "valor": 15}]}""")
				.andReturn().getResponse().getContentAsString();
		long cancelada = Long.parseLong(corpo.replaceAll("^\\{\"id\":(\\d+).*$", "$1"));
		enviar("/api/vendas/%d/cancelar".formatted(cancelada), "{\"motivo\": \"Teste\"}").andExpect(status().isOk());
		enviar("/api/caixa/suprimento", "{\"valor\": 20, \"motivo\": \"Mais troco\"}").andExpect(status().isOk());
		enviar("/api/caixa/sangria", "{\"valor\": 10, \"motivo\": \"Lanche\"}").andExpect(status().isOk());
	}

	@Test
	void previaDoFechamentoSomaPorFormaEPorDestino() throws Exception {
		montarDia();
		mvc.perform(get("/api/caixa/atual").session(sessao))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalVendas").value(320.00))
				.andExpect(jsonPath("$.dinheiroEsperadoNaGaveta").value(160.00))
				.andExpect(jsonPath("$.totaisPorForma[0].forma").value("DINHEIRO"))
				.andExpect(jsonPath("$.totaisPorForma[0].valor").value(50.00))
				.andExpect(jsonPath("$.totaisPorForma[2].forma").value("CREDITO"))
				.andExpect(jsonPath("$.totaisPorForma[2].valor").value(120.00))
				.andExpect(jsonPath("$.destinos[0].destino").value("GAVETA"))
				.andExpect(jsonPath("$.destinos[0].esperado").value(160.00))
				.andExpect(jsonPath("$.destinos[0].conferido").doesNotExist())
				.andExpect(jsonPath("$.destinos[1].destino").value("MAQUINETA"))
				.andExpect(jsonPath("$.destinos[1].esperado").value(230.00))
				.andExpect(jsonPath("$.destinos[2].destino").value("CONTA_CNPJ"))
				.andExpect(jsonPath("$.destinos[2].esperado").value(40.00));
	}

	@Test
	void fechaQuandoTudoBate() throws Exception {
		montarDia();
		String corpo = enviar("/api/caixa/fechar", """
				{"dinheiroNaGaveta": 160, "maquineta": 230, "contaCnpj": 40}""")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.situacao").value("FECHADA"))
				.andExpect(jsonPath("$.fechadaPor").value(idUsuaria))
				.andExpect(jsonPath("$.destinos[0].conferido").value(160.00))
				.andExpect(jsonPath("$.destinos[0].diferenca").value(0.00))
				.andExpect(jsonPath("$.destinos[1].diferenca").value(0.00))
				.andExpect(jsonPath("$.observacaoFechamento").doesNotExist())
				.andReturn().getResponse().getContentAsString();
		long id = Long.parseLong(corpo.replaceAll("^\\{\"id\":(\\d+).*$", "$1"));

		mvc.perform(get("/api/caixa/atual").session(sessao)).andExpect(status().isNoContent());
		mvc.perform(get("/api/caixa/sessoes/" + id).session(sessao))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.situacao").value("FECHADA"))
				.andExpect(jsonPath("$.destinos[2].conferido").value(40.00));

		enviar("/api/vendas", """
				{"valorTotal": 10, "pagamentos": [{"forma": "DINHEIRO", "valor": 10}]}""")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("O caixa está fechado. Abra o caixa para continuar."));
	}

	@Test
	void diferencaExigeObservacaoEFicaRegistrada() throws Exception {
		montarDia();
		enviar("/api/caixa/fechar", """
				{"dinheiroNaGaveta": 155, "maquineta": 230, "contaCnpj": 40, "observacao": "  "}""")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value(
						"O conferido não bate com o esperado. Explique a diferença na observação para fechar o caixa."));

		enviar("/api/caixa/fechar", """
				{"dinheiroNaGaveta": 155, "maquineta": 232.50, "contaCnpj": 40, "observacao": "Troco dado a mais"}""")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.destinos[0].diferenca").value(-5.00))
				.andExpect(jsonPath("$.destinos[1].diferenca").value(2.50))
				.andExpect(jsonPath("$.destinos[2].diferenca").value(0.00))
				.andExpect(jsonPath("$.observacaoFechamento").value("Troco dado a mais"));
	}

	@Test
	void fechaSemConferirComOValorCalculado() throws Exception {
		montarDia();
		String corpo = enviar("/api/caixa/fechar", "{}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.situacao").value("FECHADA"))
				.andExpect(jsonPath("$.destinos[0].esperado").value(160.00))
				.andExpect(jsonPath("$.destinos[0].conferido").doesNotExist())
				.andExpect(jsonPath("$.destinos[0].diferenca").doesNotExist())
				.andExpect(jsonPath("$.destinos[2].conferido").doesNotExist())
				.andReturn().getResponse().getContentAsString();
		long id = Long.parseLong(corpo.replaceAll("^\\{\"id\":(\\d+).*$", "$1"));
		// o esperado fica gravado no momento do fechamento
		mvc.perform(get("/api/caixa/sessoes/" + id).session(sessao))
				.andExpect(jsonPath("$.destinos[1].esperado").value(230.00))
				.andExpect(jsonPath("$.destinos[1].conferido").doesNotExist());
	}

	@Test
	void confereSoAGavetaEODemaisFicaSemConferencia() throws Exception {
		montarDia();
		enviar("/api/caixa/fechar", "{\"dinheiroNaGaveta\": 158}")
				.andExpect(status().isUnprocessableContent());
		enviar("/api/caixa/fechar", "{\"dinheiroNaGaveta\": 158, \"observacao\": \"Faltou troco\"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.destinos[0].conferido").value(158.00))
				.andExpect(jsonPath("$.destinos[0].diferenca").value(-2.00))
				.andExpect(jsonPath("$.destinos[1].conferido").doesNotExist())
				.andExpect(jsonPath("$.observacaoFechamento").value("Faltou troco"));
	}

	@Test
	void naoFechaSemCaixaAberto() throws Exception {
		enviar("/api/caixa/fechar", """
				{"dinheiroNaGaveta": 0, "maquineta": 0, "contaCnpj": 0}""")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("O caixa está fechado. Abra o caixa para continuar."));
	}

	@Test
	void validaOsValoresConferidos() throws Exception {
		abrirCaixa("0");
		enviar("/api/caixa/fechar", """
				{"maquineta": -1, "contaCnpj": 0.001}""")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.campos.dinheiroNaGaveta").doesNotExist())
				.andExpect(jsonPath("$.campos.maquineta").value("O valor não pode ser negativo."))
				.andExpect(jsonPath("$.campos.contaCnpj").value("Use no máximo 2 casas decimais."));
	}

	@Test
	void sangriaNaoPassaDoDinheiroNaGaveta() throws Exception {
		abrirCaixa("50");
		enviar("/api/caixa/sangria", "{\"valor\": 60, \"motivo\": \"Banco\"}")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem")
						.value("A sangria (R$ 60,00) é maior que o dinheiro esperado na gaveta (R$ 50,00)."));

		vender("PIX_CNPJ", "100");
		enviar("/api/caixa/sangria", "{\"valor\": 60, \"motivo\": \"Banco\"}").andExpect(status().isUnprocessableContent());

		vender("DINHEIRO", "30");
		enviar("/api/caixa/sangria", "{\"valor\": 60, \"motivo\": \"Banco\"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.dinheiroEsperadoNaGaveta").value(20.00));
	}

	@Test
	void sessaoInexistente() throws Exception {
		mvc.perform(get("/api/caixa/sessoes/999999").session(sessao))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.mensagem").value("Caixa não encontrado."));
	}

}
