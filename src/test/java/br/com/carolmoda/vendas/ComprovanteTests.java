package br.com.carolmoda.vendas;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import br.com.carolmoda.TesteDeApi;
import com.jayway.jsonpath.JsonPath;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ComprovanteTests extends TesteDeApi {

	@BeforeEach
	void abrirCaixa() throws Exception {
		enviar("/api/caixa/abrir", "{\"trocoInicial\": 100}").andExpect(status().isCreated());
	}

	ResultActions enviar(String rota, String json) throws Exception {
		return mvc.perform(post(rota).session(sessao).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json));
	}

	long id(ResultActions r, String caminho) throws Exception {
		return ((Number) JsonPath.read(r.andReturn().getResponse().getContentAsString(), caminho)).longValue();
	}

	@Test
	void comprovanteDeVendaComEntradaECrediario() throws Exception {
		long maria = id(enviar("/api/clientes", "{\"nome\": \"Maria das Dores\", \"telefone\": \"79998124410\"}"), "$.id");
		long venda = id(enviar("/api/vendas", """
				{"valorTotal": 300, "descricao": "2 blusas e 1 sandália", "clienteId": %d, "dinheiroRecebido": 100,
				 "pagamentos": [{"forma": "DINHEIRO", "valor": 60}, {"forma": "CREDIARIO", "valor": 240}],
				 "crediario": {"parcelas": 4}}""".formatted(maria)).andExpect(status().isCreated()), "$.id");
		String primeiro = LocalDate.now().plusMonths(1).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));

		mvc.perform(get("/api/vendas/%d/comprovante".formatted(venda)).session(sessao))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.loja.nomeDaLoja").value("Carol Moda"))
				.andExpect(jsonPath("$.numero").value(venda))
				.andExpect(jsonPath("$.atendidaPor").value("Usuária de Teste"))
				.andExpect(jsonPath("$.cliente").value("Maria das Dores"))
				.andExpect(jsonPath("$.total").value(300.00))
				.andExpect(jsonPath("$.troco").value(40.00))
				.andExpect(jsonPath("$.parcelas.length()").value(4))
				.andExpect(jsonPath("$.parcelas[0].totalDeParcelas").value(4))
				.andExpect(jsonPath("$.parcelas[0].valor").value(60.00))
				.andExpect(jsonPath("$.cancelada").value(false))
				.andExpect(jsonPath("$.textoWhatsApp").value(startsWith("*Carol Moda* · comprovante da compra de ")))
				.andExpect(jsonPath("$.textoWhatsApp").value(containsString("\n2 blusas e 1 sandália\nTotal: R$ 300,00\n"
						+ "Dinheiro: R$ 60,00 (troco R$ 40,00)\nCrediário: R$ 240,00\nParcelas do crediário:\n1/4 vence " + primeiro
						+ ": R$ 60,00\n")))
				.andExpect(jsonPath("$.textoWhatsApp").value(containsString("Obrigada pela preferência!\nNão é documento fiscal.")))
				.andExpect(jsonPath("$.linkWhatsApp").value(startsWith("https://wa.me/5579998124410?text=*Carol%20Moda*")));
	}

	@Test
	void vendaSemClienteNaoTemLinkEMostraParcelasDoCartao() throws Exception {
		long venda = id(enviar("/api/vendas", """
				{"valorTotal": 189.90, "descricao": "Vestido midi", "pagamentos": [{"forma": "CREDITO", "valor": 189.90, "parcelasNoCartao": 3}]}""")
				.andExpect(status().isCreated()), "$.id");
		mvc.perform(get("/api/vendas/%d/comprovante".formatted(venda)).session(sessao))
				.andExpect(jsonPath("$.cliente").doesNotExist())
				.andExpect(jsonPath("$.linkWhatsApp").doesNotExist())
				.andExpect(jsonPath("$.parcelas.length()").value(0))
				.andExpect(jsonPath("$.textoWhatsApp").value(containsString("Crédito em 3x: R$ 189,90")));
	}

	@Test
	void vendaCanceladaSaiMarcada() throws Exception {
		long venda = id(enviar("/api/vendas", """
				{"valorTotal": 50, "pagamentos": [{"forma": "PIX_CNPJ", "valor": 50}]}""").andExpect(status().isCreated()), "$.id");
		enviar("/api/vendas/%d/cancelar".formatted(venda), "{\"motivo\": \"Errada\"}").andExpect(status().isOk());
		mvc.perform(get("/api/vendas/%d/comprovante".formatted(venda)).session(sessao))
				.andExpect(jsonPath("$.cancelada").value(true))
				.andExpect(jsonPath("$.textoWhatsApp").value(containsString("\nVENDA CANCELADA\n")))
				.andExpect(jsonPath("$.textoWhatsApp").value(containsString("Pix no CNPJ: R$ 50,00")));
	}

	@Test
	void vendaInexistente() throws Exception {
		mvc.perform(get("/api/vendas/999999/comprovante").session(sessao)).andExpect(status().isNotFound());
	}

}
