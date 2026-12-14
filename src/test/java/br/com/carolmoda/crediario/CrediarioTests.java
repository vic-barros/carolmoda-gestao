package br.com.carolmoda.crediario;

import java.time.LocalDate;
import java.time.YearMonth;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

import br.com.carolmoda.TesteDeApi;
import com.jayway.jsonpath.JsonPath;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CrediarioTests extends TesteDeApi {

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	EntityManager em;

	LocalDate hoje = LocalDate.now();
	long maria;

	@BeforeEach
	void prepararDia() throws Exception {
		enviar("/api/caixa/abrir", "{\"trocoInicial\": 100}").andExpect(status().isCreated());
		maria = cadastrarCliente("Maria das Dores", "79998124410");
	}

	ResultActions enviar(String rota, String json) throws Exception {
		return mvc.perform(post(rota).session(sessao).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json));
	}

	String corpo(ResultActions resultado) throws Exception {
		return resultado.andReturn().getResponse().getContentAsString();
	}

	long cadastrarCliente(String nome, String telefone) throws Exception {
		String json = corpo(enviar("/api/clientes", "{\"nome\": \"%s\", \"telefone\": \"%s\"}".formatted(nome, telefone))
				.andExpect(status().isCreated()));
		return ((Number) JsonPath.read(json, "$.id")).longValue();
	}

	/** Venda toda no crediário; devolve o id da conta. */
	long venderNoCrediario(long cliente, String valor, String prazos) throws Exception {
		String json = corpo(enviar("/api/vendas", """
				{"valorTotal": %s, "clienteId": %d, "pagamentos": [{"forma": "CREDIARIO", "valor": %s}], "crediario": %s}"""
				.formatted(valor, cliente, valor, prazos)).andExpect(status().isCreated()));
		return ((Number) JsonPath.read(json, "$.crediario.id")).longValue();
	}

	ResultActions receber(long cliente, String json) throws Exception {
		return enviar("/api/crediario/clientes/%d/recebimentos".formatted(cliente), json);
	}

	ResultActions extrato(long cliente) throws Exception {
		return mvc.perform(get("/api/crediario/clientes/%d/extrato".formatted(cliente)).session(sessao));
	}

	/** Muda o vencimento direto no banco, para simular parcelas que já venceram. */
	void mudarVencimento(long conta, int numero, LocalDate vencimento) {
		em.flush();
		jdbc.update("update parcela set vencimento = ? where conta_id = ? and numero = ?", vencimento, conta, numero);
		em.clear();
	}

	@Test
	void vendaNoCrediarioGeraParcelasComCentavosNaPrimeira() throws Exception {
		enviar("/api/vendas", """
				{"valorTotal": 100, "clienteId": %d, "pagamentos": [{"forma": "CREDIARIO", "valor": 100}],
				 "crediario": {"parcelas": 3}}""".formatted(maria))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.clienteId").value(maria))
				.andExpect(jsonPath("$.pagamentos[0].destino").doesNotExist())
				.andExpect(jsonPath("$.crediario.situacao").value("ABERTA"))
				.andExpect(jsonPath("$.crediario.saldo").value(100.00))
				.andExpect(jsonPath("$.crediario.intervaloDias").doesNotExist())
				.andExpect(jsonPath("$.crediario.parcelas.length()").value(3))
				.andExpect(jsonPath("$.crediario.parcelas[0].valor").value(33.34))
				.andExpect(jsonPath("$.crediario.parcelas[1].valor").value(33.33))
				.andExpect(jsonPath("$.crediario.parcelas[2].valor").value(33.33))
				.andExpect(jsonPath("$.crediario.parcelas[0].vencimento").value(hoje.plusMonths(1).toString()))
				.andExpect(jsonPath("$.crediario.parcelas[1].vencimento").value(hoje.plusMonths(2).toString()))
				.andExpect(jsonPath("$.crediario.parcelas[2].vencimento").value(hoje.plusMonths(3).toString()))
				.andExpect(jsonPath("$.crediario.parcelas[0].situacao").value("A_VENCER"));
	}

	@Test
	void vendaComEntradaEPrazosEscolhidos() throws Exception {
		enviar("/api/vendas", """
				{"valorTotal": 300, "clienteId": %d, "dinheiroRecebido": 100,
				 "pagamentos": [{"forma": "DINHEIRO", "valor": 60}, {"forma": "CREDIARIO", "valor": 240}],
				 "crediario": {"parcelas": 4, "primeiroVencimento": "%s", "intervaloDias": 15}}"""
				.formatted(maria, hoje.plusDays(10)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.troco").value(40.00))
				.andExpect(jsonPath("$.crediario.valorTotal").value(240.00))
				.andExpect(jsonPath("$.crediario.parcelas[0].valor").value(60.00))
				.andExpect(jsonPath("$.crediario.parcelas[0].vencimento").value(hoje.plusDays(10).toString()))
				.andExpect(jsonPath("$.crediario.parcelas[3].vencimento").value(hoje.plusDays(55).toString()));

		mvc.perform(get("/api/caixa/atual").session(sessao))
				.andExpect(jsonPath("$.totalVendas").value(300.00))
				.andExpect(jsonPath("$.totalVendasNoCrediario").value(240.00))
				.andExpect(jsonPath("$.dinheiroEsperadoNaGaveta").value(160.00))
				.andExpect(jsonPath("$.totaisPorForma[?(@.forma=='CREDIARIO')].valor").value(240.00));
	}

	@Test
	void crediarioExigeClienteEPrazos() throws Exception {
		enviar("/api/vendas", """
				{"valorTotal": 100, "pagamentos": [{"forma": "CREDIARIO", "valor": 100}], "crediario": {"parcelas": 2}}""")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Venda no crediário precisa de uma cliente cadastrada."));
		enviar("/api/vendas", """
				{"valorTotal": 100, "clienteId": %d, "pagamentos": [{"forma": "CREDIARIO", "valor": 100}]}"""
				.formatted(maria))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Informe em quantas parcelas fica a parte do crediário."));
		enviar("/api/vendas", """
				{"valorTotal": 100, "clienteId": %d, "pagamentos": [{"forma": "DEBITO", "valor": 100}],
				 "crediario": {"parcelas": 2}}""".formatted(maria))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Parcelas só valem quando parte da venda é paga no crediário."));
		enviar("/api/vendas", """
				{"valorTotal": 100, "clienteId": %d, "pagamentos": [{"forma": "CREDIARIO", "valor": 100}],
				 "crediario": {"parcelas": 5}}""".formatted(maria))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.campos['crediario.parcelas']").value("O crediário pode ser de 1 a 4 parcelas."));
		enviar("/api/vendas", """
				{"valorTotal": 100, "clienteId": %d, "pagamentos": [{"forma": "CREDIARIO", "valor": 100}],
				 "crediario": {"parcelas": 2, "primeiroVencimento": "%s"}}""".formatted(maria, hoje))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("O primeiro vencimento precisa ser depois de hoje."));
		enviar("/api/vendas", """
				{"valorTotal": 100, "clienteId": 999999, "pagamentos": [{"forma": "CREDIARIO", "valor": 100}],
				 "crediario": {"parcelas": 2}}""")
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.mensagem").value("Cliente não encontrada."));

		mvc.perform(get("/api/vendas").session(sessao)).andExpect(jsonPath("$.vendas.length()").value(0));
	}

	@Test
	void naoVendeParaClienteInativa() throws Exception {
		long ana = cadastrarCliente("Ana Inativa", "79991112222");
		mvc.perform(post("/api/clientes/{id}/inativar", ana).session(sessao).with(csrf()))
				.andExpect(status().isNoContent());
		enviar("/api/vendas", """
				{"valorTotal": 100, "clienteId": %d, "pagamentos": [{"forma": "CREDIARIO", "valor": 100}],
				 "crediario": {"parcelas": 2}}""".formatted(ana))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Esta cliente está inativa. Reative o cadastro para vender para ela."));
	}

	@Test
	void parcelasMensaisVencemNoMesmoDiaOuNoUltimoDiaDoMes() throws Exception {
		LocalDate fimDeJaneiro = LocalDate.of(hoje.getYear() + 1, 1, 31);
		mvc.perform(get("/api/crediario/simulacao?valor=300&parcelas=3&primeiroVencimento=" + fimDeJaneiro).session(sessao))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].vencimento").value(fimDeJaneiro.toString()))
				.andExpect(jsonPath("$[1].vencimento").value(YearMonth.of(hoje.getYear() + 1, 2).atEndOfMonth().toString()))
				.andExpect(jsonPath("$[2].vencimento").value(LocalDate.of(hoje.getYear() + 1, 3, 31).toString()));
	}

	@Test
	void simulaAsParcelas() throws Exception {
		mvc.perform(get("/api/crediario/simulacao?valor=100&parcelas=3").session(sessao))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(3))
				.andExpect(jsonPath("$[0].valor").value(33.34))
				.andExpect(jsonPath("$[1].valor").value(33.33))
				.andExpect(jsonPath("$[0].vencimento").value(hoje.plusMonths(1).toString()));
		mvc.perform(get("/api/crediario/simulacao?valor=0.03&parcelas=4").session(sessao))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("O valor é pequeno demais para dividir em 4 parcelas."));
	}

	@Test
	void recebimentoAbateDaParcelaMaisAntigaPrimeiro() throws Exception {
		long contaA = venderNoCrediario(maria, "200", "{\"parcelas\": 2}");
		long contaB = venderNoCrediario(maria, "90", "{\"parcelas\": 1, \"primeiroVencimento\": \"%s\"}"
				.formatted(hoje.plusDays(20)));
		mudarVencimento(contaA, 1, hoje.minusDays(10));

		receber(maria, "{\"valor\": 150, \"forma\": \"PIX_CNPJ\"}")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.abatimentos.length()").value(2))
				.andExpect(jsonPath("$.abatimentos[0].contaId").value(contaA))
				.andExpect(jsonPath("$.abatimentos[0].numeroDaParcela").value(1))
				.andExpect(jsonPath("$.abatimentos[0].valor").value(100.00))
				.andExpect(jsonPath("$.abatimentos[1].contaId").value(contaB))
				.andExpect(jsonPath("$.abatimentos[1].valor").value(50.00))
				.andExpect(jsonPath("$.saldoDevedor").value(140.00))
				.andExpect(jsonPath("$.recebidoPor").value(idUsuaria));
	}

	@Test
	void clienteEscolheACompraQueEstaPagando() throws Exception {
		long contaA = venderNoCrediario(maria, "200", "{\"parcelas\": 2}");
		long contaB = venderNoCrediario(maria, "90", "{\"parcelas\": 1, \"primeiroVencimento\": \"%s\"}"
				.formatted(hoje.plusDays(20)));
		mudarVencimento(contaA, 1, hoje.minusDays(10));

		// A parcela da compra A está vencida, mas a cliente quer quitar a compra B.
		receber(maria, "{\"valor\": 90, \"forma\": \"DINHEIRO\", \"contaId\": %d}".formatted(contaB))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.abatimentos.length()").value(1))
				.andExpect(jsonPath("$.abatimentos[0].contaId").value(contaB))
				.andExpect(jsonPath("$.abatimentos[0].valor").value(90.00))
				.andExpect(jsonPath("$.saldoDevedor").value(200.00));
		extrato(maria)
				.andExpect(jsonPath("$.contas[?(@.id==%d)].situacao".formatted(contaB)).value("QUITADA"))
				.andExpect(jsonPath("$.contas[?(@.id==%d)].saldo".formatted(contaA)).value(200.00));

		// Dentro da compra escolhida, abate da parcela mais antiga para a mais nova.
		receber(maria, "{\"valor\": 150, \"forma\": \"PIX_CNPJ\", \"contaId\": %d}".formatted(contaA))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.abatimentos[0].numeroDaParcela").value(1))
				.andExpect(jsonPath("$.abatimentos[0].valor").value(100.00))
				.andExpect(jsonPath("$.abatimentos[1].numeroDaParcela").value(2))
				.andExpect(jsonPath("$.abatimentos[1].valor").value(50.00));
	}

	@Test
	void naoRecebeMaisQueOQueFaltaNaCompraNemDeCompraDeOutraCliente() throws Exception {
		long contaA = venderNoCrediario(maria, "200", "{\"parcelas\": 2}");
		venderNoCrediario(maria, "90", "{\"parcelas\": 1}");
		long joana = cadastrarCliente("Joana Silva", "79993334444");
		long contaDaJoana = venderNoCrediario(joana, "50", "{\"parcelas\": 1}");

		receber(maria, "{\"valor\": 250, \"forma\": \"PIX_CNPJ\", \"contaId\": %d}".formatted(contaA))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem")
						.value("O valor (R$ 250,00) é maior que o que falta pagar nesta compra (R$ 200,00)."));
		receber(maria, "{\"valor\": 10, \"forma\": \"PIX_CNPJ\", \"contaId\": %d}".formatted(contaDaJoana))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Esta compra não é desta cliente."));
		receber(maria, "{\"valor\": 200, \"forma\": \"PIX_CNPJ\", \"contaId\": %d}".formatted(contaA))
				.andExpect(status().isCreated());
		receber(maria, "{\"valor\": 10, \"forma\": \"PIX_CNPJ\", \"contaId\": %d}".formatted(contaA))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Esta compra já está paga ou foi cancelada."));
	}

	@Test
	void caixaSeparaVendasERecebimentosEmCadaForma() throws Exception {
		venderNoCrediario(maria, "200", "{\"parcelas\": 2}");
		enviar("/api/vendas", """
				{"valorTotal": 70, "pagamentos": [{"forma": "PIX_CNPJ", "valor": 70}]}""").andExpect(status().isCreated());
		receber(maria, "{\"valor\": 100, \"forma\": \"PIX_CNPJ\"}").andExpect(status().isCreated());

		mvc.perform(get("/api/caixa/atual").session(sessao))
				.andExpect(jsonPath("$.totaisPorForma[?(@.forma=='PIX_CNPJ')].vendas").value(70.00))
				.andExpect(jsonPath("$.totaisPorForma[?(@.forma=='PIX_CNPJ')].recebimentos").value(100.00))
				.andExpect(jsonPath("$.totaisPorForma[?(@.forma=='PIX_CNPJ')].valor").value(170.00))
				.andExpect(jsonPath("$.totaisPorForma[?(@.forma=='CREDIARIO')].vendas").value(200.00))
				.andExpect(jsonPath("$.totaisPorForma[?(@.forma=='CREDIARIO')].recebimentos").value(0.00));
	}

	@Test
	void pagamentoParcialApareceNoExtrato() throws Exception {
		long conta = venderNoCrediario(maria, "200", "{\"parcelas\": 2}");
		mudarVencimento(conta, 1, hoje.minusDays(10));
		receber(maria, "{\"valor\": 30, \"forma\": \"DINHEIRO\", \"dinheiroRecebido\": 50, \"observacao\": \"Pagou parte\"}")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.troco").value(20.00));

		extrato(maria)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.cliente.nome").value("Maria das Dores"))
				.andExpect(jsonPath("$.saldoDevedor").value(170.00))
				.andExpect(jsonPath("$.totalVencido").value(70.00))
				.andExpect(jsonPath("$.contas[0].parcelas[0].pago").value(30.00))
				.andExpect(jsonPath("$.contas[0].parcelas[0].saldo").value(70.00))
				.andExpect(jsonPath("$.contas[0].parcelas[0].situacao").value("VENCIDA"))
				.andExpect(jsonPath("$.contas[0].parcelas[0].diasDeAtraso").value(10))
				.andExpect(jsonPath("$.contas[0].parcelas[1].situacao").value("A_VENCER"))
				.andExpect(jsonPath("$.recebimentos.length()").value(1))
				.andExpect(jsonPath("$.recebimentos[0].observacao").value("Pagou parte"))
				.andExpect(jsonPath("$.recebimentos[0].abatimentos[0].numeroDaParcela").value(1));
	}

	@Test
	void quitaAConta() throws Exception {
		venderNoCrediario(maria, "100", "{\"parcelas\": 3}");
		receber(maria, "{\"valor\": 100, \"forma\": \"DEBITO\"}")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.abatimentos.length()").value(3))
				.andExpect(jsonPath("$.saldoDevedor").value(0.00));

		extrato(maria)
				.andExpect(jsonPath("$.contas[0].situacao").value("QUITADA"))
				.andExpect(jsonPath("$.contas[0].parcelas[2].situacao").value("PAGA"));

		receber(maria, "{\"valor\": 10, \"forma\": \"DEBITO\"}")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Esta cliente não tem parcelas em aberto no crediário."));
	}

	@Test
	void conferaAsRegrasDoRecebimento() throws Exception {
		venderNoCrediario(maria, "100", "{\"parcelas\": 2}");
		receber(maria, "{\"valor\": 100.01, \"forma\": \"DINHEIRO\"}")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("O valor (R$ 100,01) é maior que o saldo devedor da cliente (R$ 100,00)."));
		receber(maria, "{\"valor\": 10, \"forma\": \"CREDIARIO\"}")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Escolha como a cliente está pagando: dinheiro, cartão ou Pix."));
		receber(maria, "{\"valor\": 10, \"forma\": \"PIX_MAQUINETA\", \"dinheiroRecebido\": 20}")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Dinheiro recebido só vale para pagamento em dinheiro."));
		receber(maria, "{\"valor\": 50, \"forma\": \"DINHEIRO\", \"dinheiroRecebido\": 20}")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("O dinheiro recebido (R$ 20,00) é menor que o valor do pagamento (R$ 50,00)."));
		receber(maria, "{\"forma\": \"DINHEIRO\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.campos.valor").value("Informe o valor."));
		receber(999999, "{\"valor\": 10, \"forma\": \"DINHEIRO\"}")
				.andExpect(status().isNotFound());
	}

	@Test
	void recebimentoEntraNoCaixaMasNaoEVenda() throws Exception {
		venderNoCrediario(maria, "100", "{\"parcelas\": 2}");
		receber(maria, "{\"valor\": 50, \"forma\": \"DINHEIRO\"}").andExpect(status().isCreated());
		receber(maria, "{\"valor\": 20, \"forma\": \"PIX_MAQUINETA\"}").andExpect(status().isCreated());

		mvc.perform(get("/api/caixa/atual").session(sessao))
				.andExpect(jsonPath("$.totalVendas").value(100.00))
				.andExpect(jsonPath("$.totalVendasNoCrediario").value(100.00))
				.andExpect(jsonPath("$.totalRecebidoCrediario").value(70.00))
				.andExpect(jsonPath("$.dinheiroEsperadoNaGaveta").value(150.00))
				.andExpect(jsonPath("$.destinos[1].esperado").value(20.00));
	}

	@Test
	void recebimentoExigeCaixaAberto() throws Exception {
		venderNoCrediario(maria, "100", "{\"parcelas\": 2}");
		enviar("/api/caixa/fechar", "{\"dinheiroNaGaveta\": 100, \"maquineta\": 0, \"contaCnpj\": 0}")
				.andExpect(status().isOk());
		receber(maria, "{\"valor\": 50, \"forma\": \"DINHEIRO\"}")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("O caixa está fechado. Abra o caixa para continuar."));
	}

	@Test
	void listaParcelasEmAberto() throws Exception {
		long joana = cadastrarCliente("Joana Silva", "79993334444");
		long contaMaria = venderNoCrediario(maria, "200", "{\"parcelas\": 2}");
		venderNoCrediario(joana, "90", "{\"parcelas\": 1, \"primeiroVencimento\": \"%s\"}".formatted(hoje.plusDays(5)));
		mudarVencimento(contaMaria, 1, hoje.minusDays(3));

		mvc.perform(get("/api/crediario/parcelas").session(sessao))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(3))
				.andExpect(jsonPath("$[0].nomeDaCliente").value("Maria das Dores"))
				.andExpect(jsonPath("$[0].situacao").value("VENCIDA"))
				.andExpect(jsonPath("$[0].diasDeAtraso").value(3))
				.andExpect(jsonPath("$[0].totalDeParcelas").value(2))
				.andExpect(jsonPath("$[1].nomeDaCliente").value("Joana Silva"))
				.andExpect(jsonPath("$[1].telefone").value("79993334444"));

		mvc.perform(get("/api/crediario/parcelas?situacao=VENCIDA").session(sessao))
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].clienteId").value(maria));
		mvc.perform(get("/api/crediario/parcelas?clienteId=" + joana).session(sessao))
				.andExpect(jsonPath("$.length()").value(1));
		mvc.perform(get("/api/crediario/parcelas?de=%s&ate=%s".formatted(hoje, hoje.plusDays(10))).session(sessao))
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].clienteId").value(joana));

		receber(maria, "{\"valor\": 100, \"forma\": \"DINHEIRO\"}").andExpect(status().isCreated());
		mvc.perform(get("/api/crediario/parcelas?situacao=VENCIDA").session(sessao))
				.andExpect(jsonPath("$.length()").value(0));
		mvc.perform(get("/api/crediario/parcelas?situacao=PAGA").session(sessao))
				.andExpect(status().isUnprocessableContent());
	}

	@Test
	void cancelarAVendaCancelaAContaSeNadaFoiPago() throws Exception {
		String json = corpo(enviar("/api/vendas", """
				{"valorTotal": 100, "clienteId": %d, "pagamentos": [{"forma": "CREDIARIO", "valor": 100}],
				 "crediario": {"parcelas": 2}}""".formatted(maria)));
		long venda = ((Number) JsonPath.read(json, "$.id")).longValue();

		enviar("/api/vendas/%d/cancelar".formatted(venda), "{\"motivo\": \"Desistiu\"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.crediario.situacao").value("CANCELADA"))
				.andExpect(jsonPath("$.crediario.saldo").value(0.00));

		extrato(maria)
				.andExpect(jsonPath("$.saldoDevedor").value(0.00))
				.andExpect(jsonPath("$.contas[0].parcelas[0].situacao").value("CANCELADA"));
		mvc.perform(get("/api/crediario/parcelas").session(sessao)).andExpect(jsonPath("$.length()").value(0));
	}

	@Test
	void naoCancelaVendaNoCrediarioComParcelaPaga() throws Exception {
		String json = corpo(enviar("/api/vendas", """
				{"valorTotal": 100, "clienteId": %d, "pagamentos": [{"forma": "CREDIARIO", "valor": 100}],
				 "crediario": {"parcelas": 2}}""".formatted(maria)));
		long venda = ((Number) JsonPath.read(json, "$.id")).longValue();
		receber(maria, "{\"valor\": 10, \"forma\": \"PIX_CNPJ\"}").andExpect(status().isCreated());

		enviar("/api/vendas/%d/cancelar".formatted(venda), "{\"motivo\": \"Desistiu\"}")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value(
						"Esta venda no crediário já tem parcela paga e não pode ser cancelada. Faça uma devolução."));
	}

	@Test
	void clienteComSaldoNaoPodeSerInativada() throws Exception {
		venderNoCrediario(maria, "100", "{\"parcelas\": 2}");
		mvc.perform(post("/api/clientes/{id}/inativar", maria).session(sessao).with(csrf()))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Esta cliente deve R$ 100,00 no crediário e não pode ser inativada."));

		receber(maria, "{\"valor\": 100, \"forma\": \"DINHEIRO\"}").andExpect(status().isCreated());
		mvc.perform(post("/api/clientes/{id}/inativar", maria).session(sessao).with(csrf()))
				.andExpect(status().isNoContent());
	}

	@Test
	void extratoDeClienteInexistente() throws Exception {
		extrato(999999)
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.mensagem").value("Cliente não encontrada."));
	}

}
