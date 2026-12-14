package br.com.carolmoda.relatorios;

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
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

class RelatoriosTests extends TesteDeApi {

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	EntityManager em;

	LocalDate hoje = LocalDate.now();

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

	long vender(String valor, String forma) throws Exception {
		return id(enviar("/api/vendas", "{\"valorTotal\": %s, \"pagamentos\": [{\"forma\": \"%s\", \"valor\": %s}]}"
				.formatted(valor, forma, valor)).andExpect(status().isCreated()), "$.id");
	}

	long cliente(String nome, String telefone) throws Exception {
		return id(enviar("/api/clientes", "{\"nome\": \"%s\", \"telefone\": \"%s\"}".formatted(nome, telefone)), "$.id");
	}

	/** Venda toda no crediário em 1x; devolve o id da conta. */
	long venderNoCrediario(long cliente, String valor) throws Exception {
		return id(enviar("/api/vendas", """
				{"valorTotal": %s, "clienteId": %d, "pagamentos": [{"forma": "CREDIARIO", "valor": %s}], "crediario": {"parcelas": 1}}"""
				.formatted(valor, cliente, valor)).andExpect(status().isCreated()), "$.crediario.id");
	}

	void moverVenda(long venda, LocalDate data) {
		em.flush();
		jdbc.update("update venda set registrada_em = ? where id = ?", data.atTime(12, 0), venda);
		em.clear();
	}

	@Test
	void movimentoDetalhadoSeparaOsDiasEListaCadaLancamento() throws Exception {
		long maria = cliente("Maria das Dores", "79998124410");
		moverVenda(vender("200", "DEBITO"), hoje.minusDays(1));
		enviar("/api/vendas", """
				{"valorTotal": 150, "descricao": "2 blusas", "clienteId": %d, "dinheiroRecebido": 100,
				 "pagamentos": [{"forma": "DINHEIRO", "valor": 50}, {"forma": "CREDIARIO", "valor": 100}],
				 "crediario": {"parcelas": 2}}""".formatted(maria)).andExpect(status().isCreated());
		long cancelada = vender("30", "PIX_CNPJ");
		enviar("/api/vendas/%d/cancelar".formatted(cancelada), "{\"motivo\": \"Teste\"}").andExpect(status().isOk());
		long recebimento = id(enviar("/api/crediario/clientes/%d/recebimentos".formatted(maria),
				"{\"valor\": 40, \"forma\": \"PIX_CNPJ\"}").andExpect(status().isCreated()), "$.id");
		enviar("/api/crediario/recebimentos/%d/estornar".formatted(recebimento), "{\"motivo\": \"Lançado em dobro\"}")
				.andExpect(status().isOk());
		enviar("/api/caixa/sangria", "{\"valor\": 20, \"motivo\": \"Depósito\"}").andExpect(status().isOk());

		mvc.perform(get("/api/relatorios/movimento/detalhado").param("de", hoje.minusDays(3).toString())
				.param("ate", hoje.toString()).session(sessao))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.dias.length()").value(2))
				.andExpect(jsonPath("$.dias[0].data").value(hoje.minusDays(1).toString()))
				.andExpect(jsonPath("$.dias[0].lancamentos.length()").value(1))
				.andExpect(jsonPath("$.dias[0].resumo.totalEntradas").value(200.00))
				.andExpect(jsonPath("$.dias[1].lancamentos.length()").value(6))
				// venda de 150: 50 em dinheiro (entrada, com troco) e 100 a prazo
				.andExpect(jsonPath("$.dias[1].lancamentos[0].detalhe").value("Maria das Dores · 2 blusas"))
				.andExpect(jsonPath("$.dias[1].lancamentos[0].entrada").value(50.00))
				.andExpect(jsonPath("$.dias[1].lancamentos[0].observacao").value("Recebeu R$ 100,00, troco R$ 50,00"))
				.andExpect(jsonPath("$.dias[1].lancamentos[1].aPrazo").value(100.00))
				.andExpect(jsonPath("$.dias[1].lancamentos[1].entrada").doesNotExist())
				// venda cancelada aparece, mas não conta
				.andExpect(jsonPath("$.dias[1].lancamentos[2].entrada").doesNotExist())
				.andExpect(jsonPath("$.dias[1].lancamentos[2].observacao", startsWith("Venda de R$ 30,00 cancelada às")))
				.andExpect(jsonPath("$.dias[1].lancamentos[3].tipo").value("Pagamento de crediário"))
				.andExpect(jsonPath("$.dias[1].lancamentos[3].observacao").value("Estornado depois"))
				.andExpect(jsonPath("$.dias[1].lancamentos[4].tipo").value("Estorno de pagamento"))
				.andExpect(jsonPath("$.dias[1].lancamentos[4].saida").value(40.00))
				.andExpect(jsonPath("$.dias[1].lancamentos[4].observacao").value("Lançado em dobro"))
				.andExpect(jsonPath("$.dias[1].lancamentos[5].tipo").value("Sangria"))
				.andExpect(jsonPath("$.dias[1].lancamentos[5].por").value("Usuária de Teste"))
				// o dia de hoje: entrou 50 + 40, saiu 40 + 20
				.andExpect(jsonPath("$.dias[1].resumo.totalEntradas").value(90.00))
				.andExpect(jsonPath("$.dias[1].resumo.totalSaidas").value(60.00))
				.andExpect(jsonPath("$.periodo.totalEntradas").value(290.00))
				.andExpect(jsonPath("$.periodo.vendidoNoCrediario").value(100.00));
	}

	@Test
	void exportaOMovimentoEmPdfEExcel() throws Exception {
		vender("80", "DINHEIRO");
		var pdf = mvc.perform(get("/api/relatorios/movimento.pdf").param("de", hoje.toString())
				.param("ate", hoje.toString()).session(sessao))
				.andExpect(status().isOk())
				.andExpect(content().contentType("application/pdf"))
				.andExpect(header().string("Content-Disposition",
						"inline; filename=\"movimento-%s.pdf\"".formatted(hoje)))
				.andReturn().getResponse().getContentAsByteArray();
		org.assertj.core.api.Assertions.assertThat(new String(pdf, 0, 5)).isEqualTo("%PDF-");

		var excel = mvc.perform(get("/api/relatorios/movimento.xlsx").param("de", hoje.minusDays(6).toString())
				.param("ate", hoje.toString()).session(sessao))
				.andExpect(status().isOk())
				.andExpect(header().string("Content-Disposition",
						"attachment; filename=\"movimento-%s-a-%s.xlsx\"".formatted(hoje.minusDays(6), hoje)))
				.andReturn().getResponse().getContentAsByteArray();
		org.assertj.core.api.Assertions.assertThat(new String(excel, 0, 2)).isEqualTo("PK");

		// período sem nada também gera o arquivo, dizendo que não houve lançamentos
		mvc.perform(get("/api/relatorios/movimento.pdf").param("de", hoje.minusDays(30).toString())
				.param("ate", hoje.minusDays(20).toString()).session(sessao))
				.andExpect(status().isOk());
		mvc.perform(get("/api/relatorios/movimento.pdf").param("de", hoje.toString())
				.param("ate", hoje.minusDays(1).toString()).session(sessao))
				.andExpect(status().isUnprocessableContent());
	}

	@Test
	void diaComFormasRecebidoEComparacaoComASemanaPassada() throws Exception {
		vender("100", "DEBITO");
		vender("50", "DINHEIRO");
		long maria = cliente("Maria das Dores", "79998124410");
		venderNoCrediario(maria, "80");
		long cancelada = vender("30", "PIX_CNPJ");
		enviar("/api/vendas/%d/cancelar".formatted(cancelada), "{\"motivo\": \"Teste\"}").andExpect(status().isOk());
		enviar("/api/crediario/clientes/%d/recebimentos".formatted(maria), "{\"valor\": 40, \"forma\": \"DINHEIRO\"}")
				.andExpect(status().isCreated());
		moverVenda(vender("120", "DEBITO"), hoje.minusDays(7));

		mvc.perform(get("/api/relatorios/dashboard/dia").session(sessao))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data").value(hoje.toString()))
				.andExpect(jsonPath("$.totalVendido").value(230.00))
				.andExpect(jsonPath("$.quantidade").value(3))
				.andExpect(jsonPath("$.ticketMedio").value(76.67))
				.andExpect(jsonPath("$.recebidoCrediario").value(40.00))
				.andExpect(jsonPath("$.pagamentosDeCrediario").value(1))
				.andExpect(jsonPath("$.porForma.length()").value(3))
				.andExpect(jsonPath("$.porForma[0].forma").value("DINHEIRO"))
				.andExpect(jsonPath("$.porForma[1].forma").value("DEBITO"))
				.andExpect(jsonPath("$.porForma[2].forma").value("CREDIARIO"))
				.andExpect(jsonPath("$.semanaAnterior.de").value(hoje.minusDays(7).toString()))
				.andExpect(jsonPath("$.semanaAnterior.total").value(120.00))
				.andExpect(jsonPath("$.semanaAnterior.variacaoPercentual").value(91.7))
				.andExpect(jsonPath("$.vendas.vendas.length()").value(4));

		mvc.perform(get("/api/relatorios/dashboard/dia?data=" + hoje.minusDays(7)).session(sessao))
				.andExpect(jsonPath("$.totalVendido").value(120.00))
				.andExpect(jsonPath("$.semanaAnterior.variacaoPercentual").doesNotExist());
	}

	@Test
	void mesComCalendarioEComparativosNoMesmoPeriodo() throws Exception {
		vender("100", "DEBITO");
		moverVenda(vender("60", "DEBITO"), hoje.minusMonths(1));
		moverVenda(vender("90", "DEBITO"), hoje.minusYears(1));
		YearMonth mes = YearMonth.from(hoje);

		mvc.perform(get("/api/relatorios/dashboard/mes").session(sessao))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.parcial").value(true))
				.andExpect(jsonPath("$.de").value(mes.atDay(1).toString()))
				.andExpect(jsonPath("$.ate").value(hoje.toString()))
				.andExpect(jsonPath("$.total").value(100.00))
				.andExpect(jsonPath("$.diasComVenda").value(1))
				.andExpect(jsonPath("$.mediaPorDiaComVenda").value(100.00))
				.andExpect(jsonPath("$.melhorDia.data").value(hoje.toString()))
				.andExpect(jsonPath("$.porDia.length()").value(mes.lengthOfMonth()))
				.andExpect(jsonPath("$.porDia[%d].total".formatted(hoje.getDayOfMonth() - 1)).value(100.00))
				.andExpect(jsonPath("$.mesAnterior.de").value(mes.minusMonths(1).atDay(1).toString()))
				.andExpect(jsonPath("$.mesAnterior.total").value(60.00))
				.andExpect(jsonPath("$.mesAnterior.variacaoPercentual").value(66.7))
				.andExpect(jsonPath("$.mesmoMesAnoAnterior.total").value(90.00))
				.andExpect(jsonPath("$.mesmoMesAnoAnterior.variacaoPercentual").value(11.1))
				.andExpect(jsonPath("$.formasComparadas[1].forma").value("DEBITO"))
				.andExpect(jsonPath("$.formasComparadas[1].atual").value(100.00))
				.andExpect(jsonPath("$.formasComparadas[1].mesAnterior").value(60.00));

		mvc.perform(get("/api/relatorios/dashboard/mes?ano=%d&mes=%d".formatted(hoje.getYear() + 1, 1)).session(sessao))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Esse mês ainda não começou."));
		mvc.perform(get("/api/relatorios/dashboard/mes?ano=2026&mes=13").session(sessao))
				.andExpect(status().isUnprocessableContent());
	}

	@Test
	void mesFechadoUsaOMesInteiro() throws Exception {
		YearMonth passado = YearMonth.from(hoje).minusMonths(2);
		moverVenda(vender("70", "PIX_MAQUINETA"), passado.atEndOfMonth());
		mvc.perform(get("/api/relatorios/dashboard/mes?ano=%d&mes=%d".formatted(passado.getYear(), passado.getMonthValue())).session(sessao))
				.andExpect(jsonPath("$.parcial").value(false))
				.andExpect(jsonPath("$.ate").value(passado.atEndOfMonth().toString()))
				.andExpect(jsonPath("$.total").value(70.00))
				.andExpect(jsonPath("$.melhorDia.data").value(passado.atEndOfMonth().toString()));
	}

	@Test
	void anoMesAMes() throws Exception {
		vender("100", "DEBITO");
		moverVenda(vender("90", "DEBITO"), hoje.minusYears(1));
		int mes = hoje.getMonthValue();
		mvc.perform(get("/api/relatorios/dashboard/ano").session(sessao))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.ano").value(hoje.getYear()))
				.andExpect(jsonPath("$.meses.length()").value(12))
				.andExpect(jsonPath("$.total").value(100.00))
				.andExpect(jsonPath("$.meses[%d].total".formatted(mes - 1)).value(100.00))
				.andExpect(jsonPath("$.meses[%d].parcial".formatted(mes - 1)).value(true));
		mvc.perform(get("/api/relatorios/dashboard/ano?ano=" + (hoje.getYear() - 1)).session(sessao))
				.andExpect(jsonPath("$.total").value(90.00))
				.andExpect(jsonPath("$.meses[%d].parcial".formatted(mes - 1)).value(false));
	}

	@Test
	void relatorioDeVendasPorVendedora() throws Exception {
		vender("100", "DEBITO");
		vender("50", "CREDITO");
		long cancelada = vender("30", "PIX_CNPJ");
		enviar("/api/vendas/%d/cancelar".formatted(cancelada), "{\"motivo\": \"Teste\"}").andExpect(status().isOk());

		mvc.perform(get("/api/relatorios/vendas?de=%s&ate=%s".formatted(hoje.minusDays(30), hoje)).session(sessao))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.resumo.quantidade").value(2))
				.andExpect(jsonPath("$.resumo.total").value(150.00))
				.andExpect(jsonPath("$.resumo.canceladas").value(1))
				.andExpect(jsonPath("$.resumo.totalCancelado").value(30.00))
				.andExpect(jsonPath("$.ticketMedio").value(75.00))
				.andExpect(jsonPath("$.porUsuaria[0].nome").value("Usuária de Teste"))
				.andExpect(jsonPath("$.porUsuaria[0].total").value(150.00))
				.andExpect(jsonPath("$.porDia.length()").value(1));

		mvc.perform(get("/api/relatorios/vendas?de=%s&ate=%s".formatted(hoje, hoje.minusDays(1))).session(sessao))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("A data final precisa ser igual ou depois da inicial."));
		mvc.perform(get("/api/relatorios/vendas?de=%s&ate=%s".formatted(hoje.minusYears(2), hoje)).session(sessao))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Escolha um período de até um ano."));
	}

	@Test
	void movimentoFinanceiro() throws Exception {
		vender("100", "DEBITO");
		vender("50", "DINHEIRO");
		long maria = cliente("Maria das Dores", "79998124410");
		venderNoCrediario(maria, "80");
		enviar("/api/crediario/clientes/%d/recebimentos".formatted(maria), "{\"valor\": 40, \"forma\": \"DINHEIRO\"}")
				.andExpect(status().isCreated());
		long pix = id(enviar("/api/crediario/clientes/%d/recebimentos".formatted(maria), "{\"valor\": 15, \"forma\": \"PIX_CNPJ\"}"), "$.id");
		enviar("/api/crediario/recebimentos/%d/estornar".formatted(pix), "{\"motivo\": \"Errado\"}").andExpect(status().isOk());
		enviar("/api/caixa/suprimento", "{\"valor\": 20, \"motivo\": \"Moedas\"}").andExpect(status().isOk());
		enviar("/api/caixa/sangria", "{\"valor\": 10, \"motivo\": \"Lanche\"}").andExpect(status().isOk());

		mvc.perform(get("/api/relatorios/movimento?de=%s&ate=%s".formatted(hoje, hoje)).session(sessao))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalEntradas").value(225.00))
				.andExpect(jsonPath("$.totalSaidas").value(25.00))
				.andExpect(jsonPath("$.saldo").value(200.00))
				.andExpect(jsonPath("$.vendidoNoCrediario").value(80.00))
				.andExpect(jsonPath("$.entradas.length()").value(5))
				.andExpect(jsonPath("$.entradas[0].descricao").value("Vendas · Dinheiro"))
				.andExpect(jsonPath("$.saidas[0].tipo").value("SANGRIA"))
				.andExpect(jsonPath("$.saidas[1].tipo").value("ESTORNO_DE_RECEBIMENTO"))
				.andExpect(jsonPath("$.porDestino[0].destino").value("GAVETA"))
				.andExpect(jsonPath("$.porDestino[0].entradas").value(110.00))
				.andExpect(jsonPath("$.porDestino[0].saldo").value(100.00))
				.andExpect(jsonPath("$.porDestino[1].saldo").value(100.00))
				.andExpect(jsonPath("$.porDestino[2].entradas").value(15.00))
				.andExpect(jsonPath("$.porDestino[2].saldo").value(0.00));
	}

	@Test
	void contasAReceberPorFaixaDeAtraso() throws Exception {
		long maria = cliente("Maria das Dores", "79998124410");
		long[] contas = { venderNoCrediario(maria, "100"), venderNoCrediario(maria, "50"), venderNoCrediario(maria, "30"),
				venderNoCrediario(maria, "20") };
		LocalDate[] vencimentos = { hoje.plusDays(10), hoje.minusDays(5), hoje.minusDays(45), hoje.minusDays(90) };
		em.flush();
		for (int i = 0; i < contas.length; i++) {
			jdbc.update("update parcela set vencimento = ? where conta_id = ?", vencimentos[i], contas[i]);
		}
		em.clear();

		mvc.perform(get("/api/relatorios/contas-a-receber").session(sessao))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalEmAberto").value(200.00))
				.andExpect(jsonPath("$.vencido").value(100.00))
				.andExpect(jsonPath("$.aVencer").value(100.00))
				.andExpect(jsonPath("$.parcelas").value(4))
				.andExpect(jsonPath("$.clientesDevendo").value(1))
				.andExpect(jsonPath("$.faixas.length()").value(4))
				.andExpect(jsonPath("$.faixas[0].valor").value(100.00))
				.andExpect(jsonPath("$.faixas[1].descricao").value("Vencido até 30 dias"))
				.andExpect(jsonPath("$.faixas[1].valor").value(50.00))
				.andExpect(jsonPath("$.faixas[2].valor").value(30.00))
				.andExpect(jsonPath("$.faixas[3].valor").value(20.00));
	}

}
