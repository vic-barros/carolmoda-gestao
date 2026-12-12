package br.com.carolmoda.vendas;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import br.com.carolmoda.TesteDeApi;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class VendasTests extends TesteDeApi {

	ResultActions enviar(String rota, String json) throws Exception {
		return mvc.perform(post(rota).session(sessao).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json));
	}

	void abrirCaixa(String troco) throws Exception {
		enviar("/api/caixa/abrir", "{\"trocoInicial\": %s}".formatted(troco)).andExpect(status().isCreated());
	}

	ResultActions vender(String json) throws Exception {
		return enviar("/api/vendas", json);
	}

	long venderERetornarId(String json) throws Exception {
		String corpo = vender(json).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		return Long.parseLong(corpo.replaceAll("^\\{\"id\":(\\d+).*$", "$1"));
	}

	@Test
	void exigeCaixaAberto() throws Exception {
		vender("""
				{"valorTotal": 50.00, "pagamentos": [{"forma": "DINHEIRO", "valor": 50.00}]}""")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("O caixa está fechado. Abra o caixa para continuar."));
	}

	@Test
	void registraVendaEmDinheiroComTroco() throws Exception {
		abrirCaixa("100");
		vender("""
				{"valorTotal": 89.90, "descricao": "  2 blusas  ", "dinheiroRecebido": 100,
				 "pagamentos": [{"forma": "DINHEIRO", "valor": 89.90}]}""")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.situacao").value("CONCLUIDA"))
				.andExpect(jsonPath("$.valorTotal").value(89.90))
				.andExpect(jsonPath("$.descricao").value("2 blusas"))
				.andExpect(jsonPath("$.dinheiroRecebido").value(100.00))
				.andExpect(jsonPath("$.troco").value(10.10))
				.andExpect(jsonPath("$.pagamentos[0].destino").value("GAVETA"))
				.andExpect(jsonPath("$.registradaPor").value(idUsuaria));
	}

	@Test
	void valorExatoEmDinheiroNaoTemTroco() throws Exception {
		abrirCaixa("0");
		vender("""
				{"valorTotal": 30, "pagamentos": [{"forma": "DINHEIRO", "valor": 30}]}""")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.troco").value(0.00))
				.andExpect(jsonPath("$.descricao").doesNotExist());
	}

	@Test
	void aceitaPagamentoMistoComDestinos() throws Exception {
		abrirCaixa("0");
		vender("""
				{"valorTotal": 250.00, "dinheiroRecebido": 60,
				 "pagamentos": [{"forma": "DINHEIRO", "valor": 50.00},
				                {"forma": "PIX_CNPJ", "valor": 100.00},
				                {"forma": "CREDITO", "valor": 100.00, "parcelasNoCartao": 3}]}""")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.troco").value(10.00))
				.andExpect(jsonPath("$.pagamentos.length()").value(3))
				.andExpect(jsonPath("$.pagamentos[?(@.forma=='PIX_CNPJ')].destino").value("CONTA_CNPJ"))
				.andExpect(jsonPath("$.pagamentos[?(@.forma=='CREDITO')].destino").value("MAQUINETA"))
				.andExpect(jsonPath("$.pagamentos[?(@.forma=='CREDITO')].parcelasNoCartao").value(3));
	}

	@Test
	void somaDosPagamentosTemQueSerOTotal() throws Exception {
		abrirCaixa("0");
		vender("""
				{"valorTotal": 100, "pagamentos": [{"forma": "DINHEIRO", "valor": 40}, {"forma": "DEBITO", "valor": 50}]}""")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem")
						.value("A soma dos pagamentos (R$ 90,00) não bate com o total da venda (R$ 100,00)."));
	}

	@Test
	void formaNaoSeRepete() throws Exception {
		abrirCaixa("0");
		vender("""
				{"valorTotal": 100, "pagamentos": [{"forma": "DEBITO", "valor": 50}, {"forma": "DEBITO", "valor": 50}]}""")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Cada forma de pagamento só pode aparecer uma vez na venda."));
	}

	@Test
	void parcelasSoNoCreditoEAteDoze() throws Exception {
		abrirCaixa("0");
		vender("""
				{"valorTotal": 100, "pagamentos": [{"forma": "DEBITO", "valor": 100, "parcelasNoCartao": 2}]}""")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Parcelas no cartão só valem para pagamento no crédito."));
		vender("""
				{"valorTotal": 100, "pagamentos": [{"forma": "CREDITO", "valor": 100, "parcelasNoCartao": 13}]}""")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("O crédito na maquineta pode ser de 1 a 12 parcelas."));
	}

	@Test
	void conferaODinheiroRecebido() throws Exception {
		abrirCaixa("0");
		vender("""
				{"valorTotal": 80, "dinheiroRecebido": 50, "pagamentos": [{"forma": "DINHEIRO", "valor": 80}]}""")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem")
						.value("O dinheiro recebido (R$ 50,00) é menor que a parte paga em dinheiro (R$ 80,00)."));
		vender("""
				{"valorTotal": 80, "dinheiroRecebido": 100, "pagamentos": [{"forma": "PIX_MAQUINETA", "valor": 80}]}""")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem")
						.value("Dinheiro recebido só vale quando parte da venda é paga em dinheiro."));
	}

	@Test
	void validaOsCampos() throws Exception {
		abrirCaixa("0");
		vender("""
				{"valorTotal": 0, "pagamentos": []}""")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.campos.valorTotal").value("O valor da venda precisa ser maior que zero."))
				.andExpect(jsonPath("$.campos.pagamentos").value("Informe pelo menos uma forma de pagamento."));
		vender("""
				{"valorTotal": 10, "pagamentos": [{"forma": "DINHEIRO", "valor": 10.999}]}""")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.campos['pagamentos[0].valor']").value("Use no máximo 2 casas decimais."));
		vender("""
				{"valorTotal": 10, "pagamentos": [{"forma": "BOLETO", "valor": 10}]}""")
				.andExpect(status().isBadRequest());
	}

	@Test
	void listaAsVendasDoDiaSemContarAsCanceladas() throws Exception {
		abrirCaixa("50");
		venderERetornarId("""
				{"valorTotal": 100, "pagamentos": [{"forma": "DEBITO", "valor": 100}]}""");
		long cancelada = venderERetornarId("""
				{"valorTotal": 40, "pagamentos": [{"forma": "DINHEIRO", "valor": 40}]}""");
		venderERetornarId("""
				{"valorTotal": 25.50, "pagamentos": [{"forma": "PIX_CNPJ", "valor": 25.50}]}""");
		enviar("/api/vendas/%d/cancelar".formatted(cancelada), "{\"motivo\": \"Lançada em dobro\"}")
				.andExpect(status().isOk());

		mvc.perform(get("/api/vendas").session(sessao))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.quantidade").value(2))
				.andExpect(jsonPath("$.totalVendido").value(125.50))
				.andExpect(jsonPath("$.vendas.length()").value(3))
				.andExpect(jsonPath("$.vendas[0].valorTotal").value(25.50));

		mvc.perform(get("/api/vendas?data=2020-01-01").session(sessao))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.quantidade").value(0))
				.andExpect(jsonPath("$.vendas.length()").value(0));
	}

	@Test
	void cancelaComMotivo() throws Exception {
		abrirCaixa("0");
		long id = venderERetornarId("""
				{"valorTotal": 60, "pagamentos": [{"forma": "CREDITO", "valor": 60}]}""");

		enviar("/api/vendas/%d/cancelar".formatted(id), "{\"motivo\": \" \"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.campos.motivo").value("Informe o motivo do cancelamento."));

		enviar("/api/vendas/%d/cancelar".formatted(id), "{\"motivo\": \"Valor digitado errado\"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.situacao").value("CANCELADA"))
				.andExpect(jsonPath("$.motivoCancelamento").value("Valor digitado errado"))
				.andExpect(jsonPath("$.canceladaPor").value(idUsuaria));

		enviar("/api/vendas/%d/cancelar".formatted(id), "{\"motivo\": \"De novo\"}")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Esta venda já foi cancelada."));
	}

	@Test
	void naoCancelaVendaDeCaixaJaFechado() throws Exception {
		abrirCaixa("0");
		long id = venderERetornarId("""
				{"valorTotal": 70, "pagamentos": [{"forma": "DEBITO", "valor": 70}]}""");
		enviar("/api/caixa/fechar", """
				{"dinheiroNaGaveta": 0, "maquineta": 70, "contaCnpj": 0}""").andExpect(status().isOk());
		abrirCaixa("0");

		enviar("/api/vendas/%d/cancelar".formatted(id), "{\"motivo\": \"Esqueci\"}")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value(
						"Esta venda é de um caixa já fechado e não pode mais ser cancelada. Faça uma devolução."));
	}

	@Test
	void naoCancelaSeFaltaDinheiroNaGavetaParaDevolver() throws Exception {
		abrirCaixa("0");
		long id = venderERetornarId("""
				{"valorTotal": 100, "pagamentos": [{"forma": "DINHEIRO", "valor": 100}]}""");
		enviar("/api/caixa/sangria", "{\"valor\": 100, \"motivo\": \"Depósito no banco\"}").andExpect(status().isOk());

		enviar("/api/vendas/%d/cancelar".formatted(id), "{\"motivo\": \"Cliente desistiu\"}")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Não há dinheiro suficiente na gaveta para devolver R$ 100,00 "
						+ "(esperado na gaveta: R$ 0,00). Registre um suprimento antes de cancelar."));
	}

	@Test
	void vendaInexistente() throws Exception {
		mvc.perform(get("/api/vendas/999999").session(sessao))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.mensagem").value("Venda não encontrada."));
	}

	@Test
	void exigeLogin() throws Exception {
		mvc.perform(get("/api/vendas")).andExpect(status().isUnauthorized());
	}

}
