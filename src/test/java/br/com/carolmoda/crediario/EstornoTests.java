package br.com.carolmoda.crediario;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import br.com.carolmoda.TesteDeApi;
import com.jayway.jsonpath.JsonPath;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class EstornoTests extends TesteDeApi {

	long maria;

	@BeforeEach
	void preparar() throws Exception {
		enviar("/api/caixa/abrir", "{\"trocoInicial\": 100}").andExpect(status().isCreated());
		maria = cadastrarCliente("Maria das Dores", "79998124410");
	}

	ResultActions enviar(String rota, String json) throws Exception {
		return mvc.perform(post(rota).session(sessao).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json));
	}

	long id(ResultActions resultado, String caminho) throws Exception {
		return ((Number) JsonPath.read(resultado.andReturn().getResponse().getContentAsString(), caminho)).longValue();
	}

	long cadastrarCliente(String nome, String telefone) throws Exception {
		return id(enviar("/api/clientes", "{\"nome\": \"%s\", \"telefone\": \"%s\"}".formatted(nome, telefone))
				.andExpect(status().isCreated()), "$.id");
	}

	long venderNoCrediario(long cliente, String valor) throws Exception {
		return id(enviar("/api/vendas", """
				{"valorTotal": %s, "clienteId": %d, "pagamentos": [{"forma": "CREDIARIO", "valor": %s}],
				 "crediario": {"parcelas": 2}}""".formatted(valor, cliente, valor)).andExpect(status().isCreated()), "$.id");
	}

	long receber(long cliente, String valor, String forma) throws Exception {
		return id(enviar("/api/crediario/clientes/%d/recebimentos".formatted(cliente),
				"{\"valor\": %s, \"forma\": \"%s\"}".formatted(valor, forma)).andExpect(status().isCreated()), "$.id");
	}

	ResultActions estornar(long recebimento, String motivo) throws Exception {
		return enviar("/api/crediario/recebimentos/%d/estornar".formatted(recebimento),
				"{\"motivo\": \"%s\"}".formatted(motivo));
	}

	@Test
	void estornoDevolveOValorParaAsParcelasETiraDoCaixa() throws Exception {
		venderNoCrediario(maria, "100");
		long recebimento = receber(maria, "50", "DINHEIRO");

		estornar(recebimento, "Valor digitado errado")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estornadoEm").exists())
				.andExpect(jsonPath("$.estornadoPor").value(idUsuaria))
				.andExpect(jsonPath("$.motivoEstorno").value("Valor digitado errado"))
				.andExpect(jsonPath("$.saldoDevedor").value(100.00));

		mvc.perform(get("/api/crediario/clientes/%d/extrato".formatted(maria)).session(sessao))
				.andExpect(jsonPath("$.saldoDevedor").value(100.00))
				.andExpect(jsonPath("$.contas[0].parcelas[0].pago").value(0.00))
				.andExpect(jsonPath("$.recebimentos.length()").value(1))
				.andExpect(jsonPath("$.recebimentos[0].motivoEstorno").value("Valor digitado errado"));

		mvc.perform(get("/api/caixa/atual").session(sessao))
				.andExpect(jsonPath("$.totalRecebidoCrediario").value(0.00))
				.andExpect(jsonPath("$.dinheiroEsperadoNaGaveta").value(100.00));
	}

	@Test
	void corrigeRecebimentoLancadoNaClienteErrada() throws Exception {
		long joana = cadastrarCliente("Joana Silva", "79993334444");
		venderNoCrediario(maria, "100");
		venderNoCrediario(joana, "80");
		long errado = receber(maria, "40", "PIX_CNPJ");

		estornar(errado, "Era da Joana").andExpect(status().isOk());
		receber(joana, "40", "PIX_CNPJ");

		mvc.perform(get("/api/crediario/clientes/%d/extrato".formatted(maria)).session(sessao))
				.andExpect(jsonPath("$.saldoDevedor").value(100.00));
		mvc.perform(get("/api/crediario/clientes/%d/extrato".formatted(joana)).session(sessao))
				.andExpect(jsonPath("$.saldoDevedor").value(40.00));
		mvc.perform(get("/api/caixa/atual").session(sessao))
				.andExpect(jsonPath("$.totalRecebidoCrediario").value(40.00))
				.andExpect(jsonPath("$.destinos[2].esperado").value(40.00));
	}

	@Test
	void estornoDeDiaFechadoSaiDoCaixaDeHoje() throws Exception {
		venderNoCrediario(maria, "100");
		long recebimento = receber(maria, "50", "DINHEIRO");
		enviar("/api/caixa/fechar", "{\"dinheiroNaGaveta\": 150, \"maquineta\": 0, \"contaCnpj\": 0}")
				.andExpect(status().isOk());
		enviar("/api/caixa/abrir", "{\"trocoInicial\": 150}").andExpect(status().isCreated());

		estornar(recebimento, "Lançado em dobro").andExpect(status().isOk());

		mvc.perform(get("/api/caixa/atual").session(sessao))
				.andExpect(jsonPath("$.totalRecebidoCrediario").value(-50.00))
				.andExpect(jsonPath("$.dinheiroEsperadoNaGaveta").value(100.00));
	}

	@Test
	void naoEstornaSeFaltaDinheiroNaGaveta() throws Exception {
		enviar("/api/caixa/fechar", "{\"dinheiroNaGaveta\": 100, \"maquineta\": 0, \"contaCnpj\": 0}")
				.andExpect(status().isOk());
		enviar("/api/caixa/abrir", "{\"trocoInicial\": 0}").andExpect(status().isCreated());
		venderNoCrediario(maria, "100");
		long recebimento = receber(maria, "50", "DINHEIRO");
		enviar("/api/caixa/sangria", "{\"valor\": 50, \"motivo\": \"Banco\"}").andExpect(status().isOk());

		estornar(recebimento, "Errado")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Não há dinheiro suficiente na gaveta para estornar R$ 50,00 "
						+ "(esperado na gaveta: R$ 0,00). Registre um suprimento antes."));
	}

	@Test
	void depoisDoEstornoAVendaPodeSerCancelada() throws Exception {
		long venda = venderNoCrediario(maria, "100");
		long recebimento = receber(maria, "10", "DEBITO");
		enviar("/api/vendas/%d/cancelar".formatted(venda), "{\"motivo\": \"Desistiu\"}")
				.andExpect(status().isUnprocessableContent());

		estornar(recebimento, "Devolver para cancelar a venda").andExpect(status().isOk());
		enviar("/api/vendas/%d/cancelar".formatted(venda), "{\"motivo\": \"Desistiu\"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.crediario.situacao").value("CANCELADA"));
	}

	@Test
	void regrasDoEstorno() throws Exception {
		venderNoCrediario(maria, "100");
		long recebimento = receber(maria, "20", "PIX_MAQUINETA");

		estornar(recebimento, " ")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.campos.motivo").value("Informe o motivo do estorno."));
		estornar(recebimento, "Errado").andExpect(status().isOk());
		estornar(recebimento, "De novo")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Este recebimento já foi estornado."));
		estornar(999999, "Errado")
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.mensagem").value("Recebimento não encontrado."));
	}

}
