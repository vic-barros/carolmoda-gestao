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

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;

import com.jayway.jsonpath.JsonPath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Duas operações ao mesmo tempo (duas abas, o celular e o computador) não podem quebrar as contas: cada teste solta
 * duas requisições juntas, várias vezes, e confere que o resultado é o de uma depois da outra.
 */
class ConcorrenciaTests extends TesteSemTransacao {

	/** Quantas vezes cada disputa se repete, para as duas requisições se cruzarem de verdade. */
	private static final int RODADAS = 12;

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

	@Test
	void duasDonasDesativandoUmaAOutraNaoDeixamOSistemaSemNinguem() throws Exception {
		for (int i = 0; i < RODADAS; i++) {
			jdbc.update("UPDATE usuario SET ativo = false WHERE login = ?", LOGIN);
			long a = usuarios.criar("Dona A", "dona-a-" + i, "senha123").id();
			long b = usuarios.criar("Dona B", "dona-b-" + i, "senha123").id();
			MockHttpSession sessaoA = logar("dona-a-" + i);
			MockHttpSession sessaoB = logar("dona-b-" + i);

			List<Integer> resultado = juntas(
					() -> codigo(mvc.perform(post("/api/usuarios/%d/desativar".formatted(b)).session(sessaoA).with(csrf()))
							.andReturn()),
					() -> codigo(mvc.perform(post("/api/usuarios/%d/desativar".formatted(a)).session(sessaoB).with(csrf()))
							.andReturn()));

			assertThat(resultado).as("rodada %d", i).containsOnlyOnce(204);
			assertThat(jdbc.queryForObject("SELECT count(*) FROM usuario WHERE ativo", Long.class))
					.as("rodada %d: alguém precisa continuar entrando", i).isEqualTo(1);
			jdbc.update("DELETE FROM usuario WHERE login IN (?, ?)", "dona-a-" + i, "dona-b-" + i);
			jdbc.update("UPDATE usuario SET ativo = true WHERE login = ?", LOGIN);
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
		}
		finally {
			duas.shutdownNow();
		}
	}

	BigDecimal saldoDeCredito(long cliente) throws Exception {
		String corpo = mvc.perform(get("/api/crediario/clientes/%d/credito".formatted(cliente)).session(sessao))
				.andReturn().getResponse().getContentAsString();
		return new BigDecimal(JsonPath.read(corpo, "$.saldo").toString());
	}

}
