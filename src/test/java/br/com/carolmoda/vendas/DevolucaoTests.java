package br.com.carolmoda.vendas;

import java.time.LocalDate;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

import br.com.carolmoda.TesteDeApi;
import com.jayway.jsonpath.JsonPath;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Devolução de venda (RF15), crédito da cliente (RF51, RN15) e prazo de troca (RN22). */
class DevolucaoTests extends TesteDeApi {

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	EntityManager em;

	long maria;

	@BeforeEach
	void preparar() throws Exception {
		enviar("/api/caixa/abrir", "{\"trocoInicial\": 100}").andExpect(status().isCreated());
		maria = id(enviar("/api/clientes", "{\"nome\": \"Maria das Dores\", \"telefone\": \"79998124410\"}"));
	}

	ResultActions enviar(String rota, String json) throws Exception {
		return mvc.perform(post(rota).session(sessao).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json));
	}

	long id(ResultActions r) throws Exception {
		return ((Number) JsonPath.read(r.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
	}

	long vender(String json) throws Exception {
		return id(enviar("/api/vendas", json).andExpect(status().isCreated()));
	}

	ResultActions devolver(long venda, String json) throws Exception {
		return enviar("/api/vendas/%d/devolucoes".formatted(venda), json);
	}

	ResultActions credito(long cliente) throws Exception {
		return mvc.perform(get("/api/crediario/clientes/%d/credito".formatted(cliente)).session(sessao));
	}

	ResultActions caixa() throws Exception {
		return mvc.perform(get("/api/caixa/atual").session(sessao));
	}

	@Test
	void devolucaoEmDinheiroSaiDaGaveta() throws Exception {
		long venda = vender("{\"valorTotal\": 80, \"pagamentos\": [{\"forma\": \"DINHEIRO\", \"valor\": 80}]}");

		devolver(venda, "{\"valor\": 30, \"motivo\": \" Blusa com defeito \", \"destino\": \"DINHEIRO\"}")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.destino").value("DINHEIRO"))
				.andExpect(jsonPath("$.motivo").value("Blusa com defeito"))
				.andExpect(jsonPath("$.registradaPor").value(idUsuaria));

		caixa().andExpect(jsonPath("$.dinheiroEsperadoNaGaveta").value(150.00))
				.andExpect(jsonPath("$.totalDevolvidoEmDinheiro").value(30.00))
				.andExpect(jsonPath("$.totalVendas").value(80.00))
				.andExpect(jsonPath("$.totaisPorForma[?(@.forma=='DINHEIRO')].vendas").value(50.00));
		mvc.perform(get("/api/vendas/%d".formatted(venda)).session(sessao))
				.andExpect(jsonPath("$.devolvido").value(30.00))
				.andExpect(jsonPath("$.devolucoes[0].valor").value(30.00));
	}

	@Test
	void naoDevolveMaisQueAVendaNemDepoisDoPrazo() throws Exception {
		long venda = vender("{\"valorTotal\": 80, \"pagamentos\": [{\"forma\": \"PIX_CNPJ\", \"valor\": 80}]}");
		devolver(venda, "{\"valor\": 50, \"motivo\": \"Troca\", \"destino\": \"DINHEIRO\"}").andExpect(status().isCreated());
		devolver(venda, "{\"valor\": 40, \"motivo\": \"Troca\", \"destino\": \"DINHEIRO\"}")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Desta venda ainda dá para devolver R$ 30,00 (já foram devolvidos R$ 50,00)."));
		devolver(venda, "{\"valor\": 200, \"motivo\": \"Troca\", \"destino\": \"DINHEIRO\"}")
				.andExpect(status().isUnprocessableContent());

		long antiga = vender("{\"valorTotal\": 60, \"pagamentos\": [{\"forma\": \"DEBITO\", \"valor\": 60}]}");
		em.flush();
		jdbc.update("update venda set registrada_em = ? where id = ?", LocalDate.now().minusDays(8).atTime(10, 0), antiga);
		em.clear();
		devolver(antiga, "{\"valor\": 60, \"motivo\": \"Troca\", \"destino\": \"DINHEIRO\"}")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem", startsWith("Esta venda é de ")))
				.andExpect(jsonPath("$.mensagem", org.hamcrest.Matchers.endsWith("e já passou o prazo de troca de 7 dias.")));

		// a loja pode aumentar o prazo (ex.: no fim de ano)
		mvc.perform(put("/api/configuracoes").session(sessao).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
				{"nomeDaLoja": "Carol Moda", "diasDeAntecedencia": 3, "textoLembreteAVencer": "a", "textoLembreteVencida": "b",
				 "prazoTrocaDias": 10}""")).andExpect(jsonPath("$.prazoTrocaDias").value(10));
		devolver(antiga, "{\"valor\": 60, \"motivo\": \"Troca\", \"destino\": \"CREDITO\", \"clienteId\": %d}".formatted(maria))
				.andExpect(status().isCreated());
		// salvar as configurações sem o prazo mantém o que estava
		mvc.perform(put("/api/configuracoes").session(sessao).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
				{"nomeDaLoja": "Carol Moda", "diasDeAntecedencia": 3, "textoLembreteAVencer": "a", "textoLembreteVencida": "b"}"""))
				.andExpect(jsonPath("$.prazoTrocaDias").value(10));
	}

	@Test
	void creditoFicaNoCadastroEPagaOutraVenda() throws Exception {
		long venda = vender("""
				{"valorTotal": 100, "clienteId": %d, "pagamentos": [{"forma": "DEBITO", "valor": 100}]}""".formatted(maria));
		devolver(venda, "{\"valor\": 100, \"motivo\": \"Não serviu\", \"destino\": \"CREDITO\"}")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.clienteId").value(maria))
				.andExpect(jsonPath("$.saldoDeCredito").value(100.00));
		credito(maria).andExpect(jsonPath("$.saldo").value(100.00))
				.andExpect(jsonPath("$.movimentos[0].tipo").value("DEVOLUCAO"))
				.andExpect(jsonPath("$.movimentos[0].descricao").value("Devolução da venda nº " + venda));

		long nova = vender("""
				{"valorTotal": 150, "clienteId": %d, "pagamentos": [{"forma": "CREDITO_DA_CLIENTE", "valor": 100},
				                                                   {"forma": "DINHEIRO", "valor": 50}]}""".formatted(maria));
		credito(maria).andExpect(jsonPath("$.saldo").value(0.00));
		// pagar com crédito não entra dinheiro: a gaveta só recebe os 50
		caixa().andExpect(jsonPath("$.dinheiroEsperadoNaGaveta").value(150.00))
				.andExpect(jsonPath("$.totaisPorForma[?(@.forma=='CREDITO_DA_CLIENTE')].vendas").value(100.00));

		enviar("/api/vendas", """
				{"valorTotal": 10, "clienteId": %d, "pagamentos": [{"forma": "CREDITO_DA_CLIENTE", "valor": 10}]}""".formatted(maria))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Esta cliente não tem crédito na loja."));
		enviar("/api/vendas", "{\"valorTotal\": 10, \"pagamentos\": [{\"forma\": \"CREDITO_DA_CLIENTE\", \"valor\": 10}]}")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Para pagar com crédito, escolha a cliente da venda."));

		// cancelar a venda paga com crédito devolve o crédito
		enviar("/api/vendas/%d/cancelar".formatted(nova), "{\"motivo\": \"Lançada errada\"}").andExpect(status().isOk());
		credito(maria).andExpect(jsonPath("$.saldo").value(100.00))
				.andExpect(jsonPath("$.movimentos[0].tipo").value("VENDA_CANCELADA"));
	}

	@Test
	void vendaSemClienteEscolheQuemFicaComOCredito() throws Exception {
		long venda = vender("{\"valorTotal\": 60, \"pagamentos\": [{\"forma\": \"DINHEIRO\", \"valor\": 60}]}");
		devolver(venda, "{\"valor\": 60, \"motivo\": \"Troca\", \"destino\": \"CREDITO\"}")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Esta venda foi sem cliente. Escolha a cliente que vai ficar com o crédito."));
		devolver(venda, "{\"valor\": 60, \"motivo\": \"Troca\", \"destino\": \"CREDITO\", \"clienteId\": %d}".formatted(maria))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.saldoDeCredito").value(60.00));
		// crédito não mexe na gaveta
		caixa().andExpect(jsonPath("$.dinheiroEsperadoNaGaveta").value(160.00));
	}

	@Test
	void creditoPagaParcelasEOEstornoDevolveOCredito() throws Exception {
		long venda = vender("""
				{"valorTotal": 200, "clienteId": %d, "pagamentos": [{"forma": "CREDIARIO", "valor": 200}],
				 "crediario": {"parcelas": 2}}""".formatted(maria));
		devolver(venda, "{\"valor\": 50, \"motivo\": \"Troca\", \"destino\": \"DINHEIRO\"}")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Esta venda teve parte no crediário. Devolva em crédito: ele pode abater as parcelas."));
		devolver(venda, "{\"valor\": 50, \"motivo\": \"Troca\", \"destino\": \"CREDITO\"}").andExpect(status().isCreated());

		enviar("/api/crediario/clientes/%d/recebimentos".formatted(maria), "{\"valor\": 60, \"forma\": \"CREDITO_DA_CLIENTE\"}")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("O crédito da cliente é de R$ 50,00, menor que R$ 60,00."));
		long recebimento = id(enviar("/api/crediario/clientes/%d/recebimentos".formatted(maria),
				"{\"valor\": 50, \"forma\": \"CREDITO_DA_CLIENTE\"}").andExpect(status().isCreated())
				.andExpect(jsonPath("$.saldoDevedor").value(150.00)));
		credito(maria).andExpect(jsonPath("$.saldo").value(0.00));
		caixa().andExpect(jsonPath("$.dinheiroEsperadoNaGaveta").value(100.00));

		enviar("/api/crediario/recebimentos/%d/estornar".formatted(recebimento), "{\"motivo\": \"Errado\"}")
				.andExpect(status().isOk());
		credito(maria).andExpect(jsonPath("$.saldo").value(50.00))
				.andExpect(jsonPath("$.movimentos[0].tipo").value("PAGAMENTO_ESTORNADO"));
	}

	@Test
	void vendaComDevolucaoNaoPodeSerCancelada() throws Exception {
		long venda = vender("{\"valorTotal\": 80, \"pagamentos\": [{\"forma\": \"DINHEIRO\", \"valor\": 80}]}");
		devolver(venda, "{\"valor\": 20, \"motivo\": \"Troca\", \"destino\": \"DINHEIRO\"}").andExpect(status().isCreated());
		enviar("/api/vendas/%d/cancelar".formatted(venda), "{\"motivo\": \"x\"}")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Esta venda já tem devolução e não pode mais ser cancelada."));
		enviar("/api/vendas/%d/cancelar".formatted(vender("{\"valorTotal\": 5, \"pagamentos\": [{\"forma\": \"DINHEIRO\", \"valor\": 5}]}")),
				"{\"motivo\": \"x\"}").andExpect(status().isOk());
	}

	@Test
	void movimentoMostraADevolucaoEmDinheiroEIgnoraOCredito() throws Exception {
		long venda = vender("""
				{"valorTotal": 100, "clienteId": %d, "pagamentos": [{"forma": "DINHEIRO", "valor": 100}]}""".formatted(maria));
		devolver(venda, "{\"valor\": 30, \"motivo\": \"Defeito\", \"destino\": \"DINHEIRO\"}").andExpect(status().isCreated());
		devolver(venda, "{\"valor\": 20, \"motivo\": \"Troca\", \"destino\": \"CREDITO\"}").andExpect(status().isCreated());
		vender("""
				{"valorTotal": 20, "clienteId": %d, "pagamentos": [{"forma": "CREDITO_DA_CLIENTE", "valor": 20}]}""".formatted(maria));
		String hoje = LocalDate.now().toString();

		mvc.perform(get("/api/relatorios/movimento").param("de", hoje).param("ate", hoje).session(sessao))
				.andExpect(jsonPath("$.totalEntradas").value(100.00))
				.andExpect(jsonPath("$.saidas[?(@.tipo=='DEVOLUCAO')].valor").value(30.00))
				.andExpect(jsonPath("$.totalSaidas").value(30.00))
				.andExpect(jsonPath("$.porDestino[?(@.destino=='GAVETA')].saldo").value(70.00));
		mvc.perform(get("/api/relatorios/movimento/detalhado").param("de", hoje).param("ate", hoje).session(sessao))
				.andExpect(jsonPath("$.dias[0].lancamentos[*].tipo", hasItem("Devolução da venda nº " + venda)))
				.andExpect(jsonPath("$.dias[0].lancamentos[*].observacao", hasItem("Virou crédito de Maria das Dores: R$ 20,00")))
				.andExpect(jsonPath("$.dias[0].lancamentos[*].observacao", hasItem("Pago com crédito da cliente")));
		mvc.perform(get("/api/relatorios/movimento.pdf").param("de", hoje).param("ate", hoje).session(sessao))
				.andExpect(status().isOk());
	}

}
