package br.com.carolmoda;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.jayway.jsonpath.JsonPath;

import br.com.carolmoda.seguranca.service.UsuarioService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Duas operações ao mesmo tempo (duas abas, o celular e o computador) não podem quebrar as contas: cada teste solta
 * duas requisições juntas, várias vezes, e confere que o resultado é o de uma depois da outra.
 * <p>
 * Estes testes <b>não</b> rodam dentro de uma transação (cada requisição grava de verdade, como na loja). Por isso
 * apagam o que criaram ao final.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ConcorrenciaTests {

	/** Quantas vezes cada disputa se repete, para as duas requisições se cruzarem de verdade. */
	private static final int RODADAS = 12;
	private static final String LOGIN = "concorrencia";

	@Autowired
	MockMvc mvc;

	@Autowired
	UsuarioService usuarios;

	@Autowired
	JdbcTemplate jdbc;

	MockHttpSession sessao;
	int telefone = 20000;

	@BeforeEach
	void preparar() throws Exception {
		limpar();
		usuarios.criar("Teste de Concorrência", LOGIN, "senha123");
		sessao = (MockHttpSession) mvc.perform(post("/api/auth/login").with(csrf())
				.contentType(MediaType.APPLICATION_JSON).content("{\"login\":\"" + LOGIN + "\",\"senha\":\"senha123\"}"))
				.andReturn().getRequest().getSession(false);
		assertThat(enviar("/api/caixa/abrir", "{\"trocoInicial\": 1000}").getResponse().getStatus()).isEqualTo(201);
	}

	/** Deixa o banco de teste como os outros testes esperam: sem dados, só a configuração da loja. */
	@AfterEach
	void limpar() {
		jdbc.execute("""
				TRUNCATE abatimento, backup_realizado, conferencia_caixa, conta_crediario, credito_cliente, devolucao,
				estorno_recebimento, familia, importacao, lembrete_enviado, movimento_caixa, pagamento_venda, parcela,
				recebimento_crediario, sessao_caixa, venda, cliente""");
		jdbc.update("DELETE FROM usuario WHERE login = ?", LOGIN);
	}

	@Test
	void creditoDaClienteNaoEUsadoDuasVezes() throws Exception {
		for (int i = 0; i < RODADAS; i++) {
			long cliente = cliente();
			long venda = vender(cliente, "100", "PIX_CNPJ");
			status(enviar("/api/vendas/%d/devolucoes".formatted(venda),
					"{\"valor\": 50, \"motivo\": \"Troca\", \"destino\": \"CREDITO\"}"), 201);
			venderNoCrediario(cliente, "200");

			String pagarComCredito = "{\"valor\": 40, \"forma\": \"CREDITO_DA_CLIENTE\"}";
			String rota = "/api/crediario/clientes/%d/recebimentos".formatted(cliente);
			List<Integer> resultado = juntas(() -> codigo(enviar(rota, pagarComCredito)),
					() -> codigo(enviar(rota, pagarComCredito)));

			assertThat(resultado).as("rodada %d", i).containsExactlyInAnyOrder(201, 422);
			assertThat(saldoDeCredito(cliente)).as("rodada %d", i).isEqualByComparingTo("10.00");
		}
	}

	@Test
	void vendaNaoEDevolvidaAlemDoValor() throws Exception {
		for (int i = 0; i < RODADAS; i++) {
			long cliente = cliente();
			long venda = vender(cliente, "100", "PIX_CNPJ");
			String rota = "/api/vendas/%d/devolucoes".formatted(venda);
			String devolver70 = "{\"valor\": 70, \"motivo\": \"Troca\", \"destino\": \"CREDITO\"}";

			List<Integer> resultado = juntas(() -> codigo(enviar(rota, devolver70)), () -> codigo(enviar(rota, devolver70)));

			assertThat(resultado).as("rodada %d", i).containsExactlyInAnyOrder(201, 422);
			assertThat(jdbc.queryForObject("SELECT sum(valor) FROM devolucao WHERE venda_id = ?", BigDecimal.class, venda))
					.as("rodada %d", i).isEqualByComparingTo("70.00");
		}
	}

	@Test
	void comCaixaFechadoADevolucaoEmCreditoTambemNaoPassaDoValor() throws Exception {
		List<Long> vendas = new ArrayList<>();
		for (int i = 0; i < RODADAS; i++) {
			vendas.add(vender(cliente(), "100", "PIX_CNPJ"));
		}
		status(enviar("/api/caixa/fechar", "{}"), 200);
		for (int i = 0; i < RODADAS; i++) {
			long venda = vendas.get(i);
			String rota = "/api/vendas/%d/devolucoes".formatted(venda);
			String devolver60 = "{\"valor\": 60, \"motivo\": \"Troca\", \"destino\": \"CREDITO\"}";

			List<Integer> resultado = juntas(() -> codigo(enviar(rota, devolver60)), () -> codigo(enviar(rota, devolver60)));

			assertThat(resultado).as("rodada %d", i).containsExactlyInAnyOrder(201, 422);
		}
	}

	@Test
	void vendaNaoECanceladaEDevolvidaAoMesmoTempo() throws Exception {
		for (int i = 0; i < RODADAS; i++) {
			long cliente = cliente();
			long venda = vender(cliente, "100", "PIX_CNPJ");

			List<Integer> resultado = juntas(
					() -> codigo(enviar("/api/vendas/%d/cancelar".formatted(venda), "{\"motivo\": \"Lançada errada\"}")),
					() -> codigo(enviar("/api/vendas/%d/devolucoes".formatted(venda),
							"{\"valor\": 30, \"motivo\": \"Troca\", \"destino\": \"CREDITO\"}")));

			assertThat(resultado).as("rodada %d", i).containsOnlyOnce(422);
			boolean cancelada = jdbc.queryForObject("SELECT situacao = 'CANCELADA' FROM venda WHERE id = ?", Boolean.class,
					venda);
			long devolucoes = jdbc.queryForObject("SELECT count(*) FROM devolucao WHERE venda_id = ?", Long.class, venda);
			assertThat(cancelada && devolucoes > 0).as("rodada %d: cancelada e devolvida", i).isFalse();
		}
	}

	@Test
	void pagamentoNaoEEstornadoDuasVezes() throws Exception {
		for (int i = 0; i < RODADAS; i++) {
			long cliente = cliente();
			venderNoCrediario(cliente, "120");
			long recebimento = id(status(enviar("/api/crediario/clientes/%d/recebimentos".formatted(cliente),
					"{\"valor\": 30, \"forma\": \"PIX_CNPJ\"}"), 201));
			String rota = "/api/crediario/recebimentos/%d/estornar".formatted(recebimento);

			List<Integer> resultado = juntas(() -> codigo(enviar(rota, "{\"motivo\": \"Errado\"}")),
					() -> codigo(enviar(rota, "{\"motivo\": \"Errado\"}")));

			assertThat(resultado).as("rodada %d: um estorna, o outro recebe a mensagem de já estornado", i)
					.containsExactlyInAnyOrder(200, 422);
		}
	}

	@Test
	void clienteNaoFicaInativaDevendo() throws Exception {
		for (int i = 0; i < RODADAS; i++) {
			long cliente = cliente();

			List<Integer> resultado = juntas(
					() -> codigo(enviar("/api/clientes/%d/inativar".formatted(cliente), "")),
					() -> codigo(enviar("/api/vendas", """
							{"valorTotal": 90, "clienteId": %d, "pagamentos": [{"forma": "CREDIARIO", "valor": 90}],
							 "crediario": {"parcelas": 2}}""".formatted(cliente))));

			assertThat(resultado).as("rodada %d", i).containsOnlyOnce(422);
			boolean ativa = jdbc.queryForObject("SELECT ativo FROM cliente WHERE id = ?", Boolean.class, cliente);
			long contas = jdbc.queryForObject("SELECT count(*) FROM conta_crediario WHERE cliente_id = ?", Long.class,
					cliente);
			assertThat(!ativa && contas > 0).as("rodada %d: inativa com dívida", i).isFalse();
		}
	}

	@Test
	void duasEdicoesDaMesmaClienteNaoSePerdem() throws Exception {
		for (int i = 0; i < RODADAS; i++) {
			long cliente = cliente();
			String rota = "/api/clientes/%d".formatted(cliente);
			List<Integer> resultado = juntas(
					() -> codigo(mvc.perform(put(rota).session(sessao).with(csrf()).contentType(MediaType.APPLICATION_JSON)
							.content("{\"nome\": \"Nome A\", \"telefone\": \"79988887777\", \"versao\": 0}")).andReturn()),
					() -> codigo(mvc.perform(put(rota).session(sessao).with(csrf()).contentType(MediaType.APPLICATION_JSON)
							.content("{\"nome\": \"Nome B\", \"telefone\": \"79988886666\", \"versao\": 0}")).andReturn()));

			assertThat(resultado).as("rodada %d: as duas partiram da mesma versão", i).containsExactlyInAnyOrder(200, 409);
		}
	}

	// ----- apoio

	/** Solta as duas chamadas ao mesmo tempo e devolve o status de cada uma. */
	List<Integer> juntas(Callable<Integer> a, Callable<Integer> b) throws Exception {
		CyclicBarrier largada = new CyclicBarrier(2);
		ExecutorService duas = Executors.newFixedThreadPool(2);
		try {
			List<Future<Integer>> futuros = new ArrayList<>();
			for (Callable<Integer> c : List.of(a, b)) {
				futuros.add(duas.submit(() -> {
					largada.await(5, TimeUnit.SECONDS);
					return c.call();
				}));
			}
			List<Integer> status = new ArrayList<>();
			for (Future<Integer> f : futuros) {
				status.add(f.get(30, TimeUnit.SECONDS));
			}
			return status;
		} finally {
			duas.shutdownNow();
		}
	}

	MvcResult enviar(String rota, String json) throws Exception {
		return mvc.perform(post(rota).session(sessao).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json))
				.andReturn();
	}

	static int codigo(MvcResult r) {
		return r.getResponse().getStatus();
	}

	static MvcResult status(MvcResult r, int esperado) throws Exception {
		assertThat(r.getResponse().getStatus()).as(r.getResponse().getContentAsString()).isEqualTo(esperado);
		return r;
	}

	static long id(MvcResult r) throws Exception {
		return ((Number) JsonPath.read(r.getResponse().getContentAsString(), "$.id")).longValue();
	}

	long cliente() throws Exception {
		telefone++;
		return id(status(enviar("/api/clientes", "{\"nome\": \"Cliente %d\", \"telefone\": \"7999%07d\"}"
				.formatted(telefone, telefone)), 201));
	}

	long vender(long cliente, String valor, String forma) throws Exception {
		return id(status(enviar("/api/vendas", "{\"valorTotal\": %s, \"clienteId\": %d, \"pagamentos\": [{\"forma\": \"%s\", \"valor\": %s}]}"
				.formatted(valor, cliente, forma, valor)), 201));
	}

	void venderNoCrediario(long cliente, String valor) throws Exception {
		status(enviar("/api/vendas", """
				{"valorTotal": %s, "clienteId": %d, "pagamentos": [{"forma": "CREDIARIO", "valor": %s}], "crediario": {"parcelas": 2}}"""
				.formatted(valor, cliente, valor)), 201);
	}

	BigDecimal saldoDeCredito(long cliente) throws Exception {
		String corpo = mvc.perform(get("/api/crediario/clientes/%d/credito".formatted(cliente)).session(sessao))
				.andReturn().getResponse().getContentAsString();
		return new BigDecimal(JsonPath.read(corpo, "$.saldo").toString());
	}

}
