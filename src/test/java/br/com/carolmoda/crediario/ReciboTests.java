package br.com.carolmoda.crediario;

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

class ReciboTests extends TesteDeApi {

	static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
	long maria;
	long recebimento;

	@BeforeEach
	void preparar() throws Exception {
		enviar("/api/caixa/abrir", "{\"trocoInicial\": 100}").andExpect(status().isCreated());
		maria = id(enviar("/api/clientes", "{\"nome\": \"Maria das Dores\", \"telefone\": \"79998124410\"}"), "$.id");
		enviar("/api/vendas", """
				{"valorTotal": 200, "clienteId": %d, "pagamentos": [{"forma": "CREDIARIO", "valor": 200}],
				 "crediario": {"parcelas": 2}}""".formatted(maria)).andExpect(status().isCreated());
		recebimento = id(enviar("/api/crediario/clientes/%d/recebimentos".formatted(maria),
				"{\"valor\": 120, \"forma\": \"DINHEIRO\", \"dinheiroRecebido\": 150}").andExpect(status().isCreated()), "$.id");
	}

	ResultActions enviar(String rota, String json) throws Exception {
		return mvc.perform(post(rota).session(sessao).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json));
	}

	long id(ResultActions r, String caminho) throws Exception {
		return ((Number) JsonPath.read(r.andReturn().getResponse().getContentAsString(), caminho)).longValue();
	}

	@Test
	void reciboMostraOQueAbateuEOSaldo() throws Exception {
		LocalDate hoje = LocalDate.now();
		String segunda = hoje.plusMonths(2).format(DATA);
		mvc.perform(get("/api/crediario/recebimentos/%d/recibo".formatted(recebimento)).session(sessao))
				.andExpect(jsonPath("$.clienteId").value(maria))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.numero").value(recebimento))
				.andExpect(jsonPath("$.loja.nomeDaLoja").value("Carol Moda"))
				.andExpect(jsonPath("$.recebidoPor").value("Usuária de Teste"))
				.andExpect(jsonPath("$.cliente").value("Maria das Dores"))
				.andExpect(jsonPath("$.valor").value(120.00))
				.andExpect(jsonPath("$.troco").value(30.00))
				.andExpect(jsonPath("$.abatimentos.length()").value(2))
				.andExpect(jsonPath("$.abatimentos[0].numero").value(1))
				.andExpect(jsonPath("$.abatimentos[0].totalDeParcelas").value(2))
				.andExpect(jsonPath("$.abatimentos[0].dataDaCompra").value(hoje.toString()))
				.andExpect(jsonPath("$.abatimentos[0].valor").value(100.00))
				.andExpect(jsonPath("$.abatimentos[1].valor").value(20.00))
				.andExpect(jsonPath("$.saldoDevedor").value(80.00))
				.andExpect(jsonPath("$.proximoVencimento").value(hoje.plusMonths(2).toString()))
				.andExpect(jsonPath("$.valorDoProximoVencimento").value(80.00))
				.andExpect(jsonPath("$.estornado").value(false))
				.andExpect(jsonPath("$.textoWhatsApp").value(startsWith("*Carol Moda* · recibo de pagamento\nMaria das Dores, recebemos R$ 120,00 em ")))
				.andExpect(jsonPath("$.textoWhatsApp").value(containsString("(Dinheiro).\nAbateu:\n1/2 da compra de " + hoje.format(DATA)
						+ ": R$ 100,00\n2/2 da compra de " + hoje.format(DATA) + ": R$ 20,00\nSaldo em " + hoje.format(DATA)
						+ ": R$ 80,00\nPróximo vencimento: " + segunda + ", R$ 80,00\nObrigada!")))
				.andExpect(jsonPath("$.linkWhatsApp").value(startsWith("https://wa.me/5579998124410?text=")));
	}

	@Test
	void quitadoNaoTemProximoVencimento() throws Exception {
		long ultimo = id(enviar("/api/crediario/clientes/%d/recebimentos".formatted(maria), "{\"valor\": 80, \"forma\": \"PIX_CNPJ\"}"), "$.id");
		mvc.perform(get("/api/crediario/recebimentos/%d/recibo".formatted(ultimo)).session(sessao))
				.andExpect(jsonPath("$.saldoDevedor").value(0.00))
				.andExpect(jsonPath("$.proximoVencimento").doesNotExist())
				.andExpect(jsonPath("$.textoWhatsApp").value(containsString("(Pix no CNPJ)")));
	}

	@Test
	void estornadoSaiMarcado() throws Exception {
		enviar("/api/crediario/recebimentos/%d/estornar".formatted(recebimento), "{\"motivo\": \"Errado\"}").andExpect(status().isOk());
		mvc.perform(get("/api/crediario/recebimentos/%d/recibo".formatted(recebimento)).session(sessao))
				.andExpect(jsonPath("$.estornado").value(true))
				.andExpect(jsonPath("$.saldoDevedor").value(200.00))
				.andExpect(jsonPath("$.textoWhatsApp").value(containsString("\nPAGAMENTO ESTORNADO\n")));
	}

	@Test
	void recebimentoInexistente() throws Exception {
		mvc.perform(get("/api/crediario/recebimentos/999999/recibo").session(sessao))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.mensagem").value("Recebimento não encontrado."));
	}

}
