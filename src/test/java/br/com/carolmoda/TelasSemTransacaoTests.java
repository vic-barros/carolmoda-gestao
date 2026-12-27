package br.com.carolmoda;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;

import br.com.carolmoda.infra.config.PropriedadesDeBackup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Abre todas as telas como na loja, sem a transação dos testes em volta. Coleções LAZY lidas fora de uma transação
 * só falham assim ({@code LazyInitializationException} vira erro 500): os testes comuns, que rodam dentro de uma
 * transação aberta, nunca veriam.
 */
class TelasSemTransacaoTests extends TesteSemTransacao {

	@Autowired
	PropriedadesDeBackup backup;

	@Test
	void todasAsTelasAbremComDadosDeVerdade() throws Exception {
		// um dia com de tudo: vendas, crediário, pagamento, estorno, devolução, crédito, sangria, família e lembrete
		long maria = cliente();
		long joana = cliente();
		long venda = vender(maria, "150", "DINHEIRO");
		long noCrediario = venderNoCrediario(maria, "300");
		status(enviar("/api/vendas", """
				{"valorTotal": 120, "clienteId": %d, "pagamentos": [{"forma": "DEBITO", "valor": 40},
				 {"forma": "CREDIARIO", "valor": 80}], "crediario": {"parcelas": 2}}""".formatted(joana)), 201);
		long recebimento = id(status(enviar("/api/crediario/clientes/%d/recebimentos".formatted(maria),
				"{\"valor\": 60, \"forma\": \"DINHEIRO\", \"dinheiroRecebido\": 100}"), 201));
		long estornado = id(status(enviar("/api/crediario/clientes/%d/recebimentos".formatted(joana),
				"{\"valor\": 20, \"forma\": \"PIX_CNPJ\"}"), 201));
		status(enviar("/api/crediario/recebimentos/%d/estornar".formatted(estornado), "{\"motivo\": \"Errado\"}"), 200);
		status(enviar("/api/vendas/%d/devolucoes".formatted(venda),
				"{\"valor\": 30, \"motivo\": \"Troca\", \"destino\": \"CREDITO\"}"), 201);
		status(enviar("/api/caixa/sangria", "{\"valor\": 50, \"motivo\": \"Depósito\"}"), 200);
		long familia = id(status(enviar("/api/crediario/familias",
				"{\"nome\": \"Família Teste\", \"clientes\": [%d, %d]}".formatted(maria, joana)), 201));
		String extrato = mvc.perform(get("/api/crediario/clientes/%d/extrato".formatted(maria)).session(sessao))
				.andReturn().getResponse().getContentAsString();
		long parcela = ((Number) com.jayway.jsonpath.JsonPath.read(extrato, "$.contas[0].parcelas[0].id")).longValue();
		status(enviar("/api/notificacoes/lembretes/parcelas/%d".formatted(parcela), ""), 201);
		long sessaoDoCaixa = ((Number) com.jayway.jsonpath.JsonPath.read(
				mvc.perform(get("/api/caixa/atual").session(sessao)).andReturn().getResponse().getContentAsString(), "$.id"))
				.longValue();

		LocalDate hoje = LocalDate.now();
		String periodo = "de=%s&ate=%s".formatted(hoje.minusDays(30), hoje);
		List<String> telas = List.of(
				"/api/auth/eu", "/api/caixa/atual", "/api/caixa/sessoes/" + sessaoDoCaixa,
				"/api/vendas", "/api/vendas/" + venda, "/api/vendas/" + noCrediario, "/api/vendas/%d/comprovante".formatted(noCrediario),
				"/api/clientes?busca=cliente", "/api/clientes/lista", "/api/clientes/" + maria,
				"/api/crediario/clientes/%d/extrato".formatted(maria), "/api/crediario/clientes/%d/extrato".formatted(joana),
				"/api/crediario/clientes/%d/credito".formatted(maria), "/api/crediario/recebimentos/%d/recibo".formatted(recebimento),
				"/api/crediario/recebimentos/%d/recibo".formatted(estornado),
				"/api/crediario/parcelas?de=%s&ate=%s".formatted(hoje.minusDays(30), hoje.plusDays(120)),
				"/api/crediario/simulacao?valor=200&parcelas=3", "/api/crediario/familias", "/api/crediario/familias/" + familia,
				"/api/notificacoes/painel", "/api/notificacoes/contador",
				"/api/relatorios/dashboard/dia", "/api/relatorios/dashboard/mes?ano=%d&mes=%d".formatted(hoje.getYear(), hoje.getMonthValue()),
				"/api/relatorios/dashboard/ano?ano=" + hoje.getYear(), "/api/relatorios/vendas?" + periodo,
				"/api/relatorios/movimento?" + periodo, "/api/relatorios/movimento/detalhado?" + periodo,
				"/api/relatorios/movimento.pdf?" + periodo, "/api/relatorios/movimento.xlsx?" + periodo,
				"/api/relatorios/contas-a-receber", "/api/configuracoes", "/api/usuarios", "/api/backups", "/api/importacao",
				"/api/importacao/modelo.xlsx");

		for (String tela : telas) {
			MvcResult r = mvc.perform(get(tela).session(sessao)).andReturn();
			assertThat(r.getResponse().getStatus()).as(tela + " → " + r.getResponse().getContentAsString()).isEqualTo(200);
		}

		// o fechamento também lê tudo do dia
		status(enviar("/api/caixa/fechar", "{}"), 200);
		assertThat(codigo(mvc.perform(get("/api/caixa/sessoes/" + sessaoDoCaixa).session(sessao)).andReturn())).isEqualTo(200);
	}

	/**
	 * Estes testes gravam de verdade e fecham o caixa. O .env da máquina pode apontar o backup para o Google Drive ou
	 * para o HD externo: se o perfil de teste não desligasse isso, cada execução copiaria dumps de teste para lá e a
	 * limpeza dos antigos apagaria backups reais.
	 */
	@Test
	void testesNuncaUsamAsPastasDeBackupDeVerdade() {
		assertThat(backup.pastaNuvem()).isEmpty();
		assertThat(backup.pastaHd()).isEmpty();
		assertThat(backup.aoFecharOCaixa()).isFalse();
		assertThat(backup.aoIniciar()).isFalse();
		assertThat(Path.of(backup.pasta()).toAbsolutePath().normalize())
				.startsWithRaw(Path.of("target").toAbsolutePath().normalize());
	}

}
