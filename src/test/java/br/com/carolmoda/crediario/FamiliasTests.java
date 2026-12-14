package br.com.carolmoda.crediario;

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

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FamiliasTests extends TesteDeApi {

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	EntityManager em;

	long mae;
	long filha;
	long vizinha;

	@BeforeEach
	void preparar() throws Exception {
		enviar("/api/caixa/abrir", "{\"trocoInicial\": 0}").andExpect(status().isCreated());
		mae = cadastrarCliente("Rita Santos", "79998124410");
		filha = cadastrarCliente("Júlia Santos", "79998124411");
		vizinha = cadastrarCliente("Vera Lima", "79998124412");
	}

	ResultActions enviar(String rota, String json) throws Exception {
		return mvc.perform(post(rota).session(sessao).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json));
	}

	long idDe(ResultActions resultado) throws Exception {
		return ((Number) JsonPath.read(resultado.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
	}

	long cadastrarCliente(String nome, String telefone) throws Exception {
		return idDe(enviar("/api/clientes", "{\"nome\": \"%s\", \"telefone\": \"%s\"}".formatted(nome, telefone))
				.andExpect(status().isCreated()));
	}

	long criarFamilia(String nome, long... clientes) throws Exception {
		String ids = String.join(",", java.util.Arrays.stream(clientes).mapToObj(String::valueOf).toList());
		return idDe(enviar("/api/crediario/familias", "{\"nome\": \"%s\", \"clientes\": [%s]}".formatted(nome, ids))
				.andExpect(status().isCreated()));
	}

	long venderNoCrediario(long cliente, String valor) throws Exception {
		String json = enviar("/api/vendas", """
				{"valorTotal": %s, "clienteId": %d, "pagamentos": [{"forma": "CREDIARIO", "valor": %s}],
				 "crediario": {"parcelas": 2}}""".formatted(valor, cliente, valor))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(json, "$.crediario.id")).longValue();
	}

	@Test
	void listaDeClientesMostraFamiliaSaldoEVencido() throws Exception {
		criarFamilia("Família Santos", mae, filha);
		long conta = venderNoCrediario(mae, "200");
		em.flush();
		jdbc.update("update parcela set vencimento = ? where conta_id = ? and numero = 1", LocalDate.now().minusDays(5),
				conta);
		em.clear();

		mvc.perform(get("/api/clientes/lista").param("busca", "santos").session(sessao))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.ativas").value(3))
				.andExpect(jsonPath("$.comSaldo").value(1))
				.andExpect(jsonPath("$.clientes.total").value(2))
				.andExpect(jsonPath("$.clientes.itens[0].cliente.nome").value("Júlia Santos"))
				.andExpect(jsonPath("$.clientes.itens[0].familia").value("Família Santos"))
				.andExpect(jsonPath("$.clientes.itens[0].saldoDevedor").value(0))
				.andExpect(jsonPath("$.clientes.itens[1].cliente.nome").value("Rita Santos"))
				.andExpect(jsonPath("$.clientes.itens[1].saldoDevedor").value(200.00))
				.andExpect(jsonPath("$.clientes.itens[1].totalVencido").value(100.00));
		mvc.perform(get("/api/clientes/lista").param("busca", "vera").session(sessao))
				.andExpect(jsonPath("$.clientes.itens[0].familia").doesNotExist());
	}

	@Test
	void fichaMostraCadaPessoaEOTotalDaFamilia() throws Exception {
		long familia = criarFamilia("  Família   Santos ", mae, filha);
		long contaDaMae = venderNoCrediario(mae, "200");
		venderNoCrediario(filha, "90");
		em.flush();
		jdbc.update("update parcela set vencimento = ? where conta_id = ? and numero = 1", LocalDate.now().minusDays(2),
				contaDaMae);
		em.clear();

		mvc.perform(get("/api/crediario/familias/" + familia).session(sessao))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.nome").value("Família Santos"))
				.andExpect(jsonPath("$.saldoDevedor").value(290.00))
				.andExpect(jsonPath("$.totalVencido").value(100.00))
				.andExpect(jsonPath("$.membros.length()").value(2))
				.andExpect(jsonPath("$.membros[0].cliente.nome").value("Júlia Santos"))
				.andExpect(jsonPath("$.membros[0].saldoDevedor").value(90.00))
				.andExpect(jsonPath("$.membros[1].cliente.nome").value("Rita Santos"))
				.andExpect(jsonPath("$.membros[1].saldoDevedor").value(200.00))
				.andExpect(jsonPath("$.membros[1].totalVencido").value(100.00));

		mvc.perform(get("/api/clientes/" + filha).session(sessao))
				.andExpect(jsonPath("$.familiaId").value(familia));
	}

	@Test
	void cadaPessoaPagaAsPropriasCompras() throws Exception {
		criarFamilia("Família Santos", mae, filha);
		venderNoCrediario(mae, "200");
		venderNoCrediario(filha, "90");

		enviar("/api/crediario/clientes/%d/recebimentos".formatted(filha), "{\"valor\": 100, \"forma\": \"DINHEIRO\"}")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("O valor (R$ 100,00) é maior que o saldo devedor da cliente (R$ 90,00)."));
		enviar("/api/crediario/clientes/%d/recebimentos".formatted(filha), "{\"valor\": 90, \"forma\": \"DINHEIRO\"}")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.saldoDevedor").value(0.00));

		mvc.perform(get("/api/crediario/clientes/%d/extrato".formatted(mae)).session(sessao))
				.andExpect(jsonPath("$.saldoDevedor").value(200.00));
	}

	@Test
	void incluiRenomeiaERetira() throws Exception {
		long familia = criarFamilia("Santos");
		enviar("/api/crediario/familias/%d/membros/%d".formatted(familia, mae), "")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.membros.length()").value(1));
		enviar("/api/crediario/familias/%d/membros/%d".formatted(familia, mae), "")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.membros.length()").value(1));

		mvc.perform(put("/api/crediario/familias/" + familia).session(sessao).with(csrf())
				.contentType(MediaType.APPLICATION_JSON).content("{\"nome\": \"Família Santos\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.nome").value("Família Santos"));

		venderNoCrediario(mae, "100");
		enviar("/api/crediario/familias/%d/membros/%d/remover".formatted(familia, mae), "")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.membros.length()").value(0))
				.andExpect(jsonPath("$.saldoDevedor").value(0.00));
		mvc.perform(get("/api/crediario/clientes/%d/extrato".formatted(mae)).session(sessao))
				.andExpect(jsonPath("$.saldoDevedor").value(100.00))
				.andExpect(jsonPath("$.cliente.familiaId").doesNotExist());

		enviar("/api/crediario/familias/%d/membros/%d/remover".formatted(familia, mae), "")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Rita Santos não faz parte desta família."));
	}

	@Test
	void clienteSoFazParteDeUmaFamilia() throws Exception {
		criarFamilia("Família Santos", mae);
		long lima = criarFamilia("Família Lima", vizinha);
		enviar("/api/crediario/familias/%d/membros/%d".formatted(lima, mae), "")
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem")
						.value("Rita Santos já faz parte da ficha \"Família Santos\". Tire ela de lá antes."));
	}

	@Test
	void buscaPorNomeSemAcento() throws Exception {
		criarFamilia("Família Conceição", mae);
		criarFamilia("Família Lima", vizinha);
		mvc.perform(get("/api/crediario/familias?busca=conceicao").session(sessao))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].nome").value("Família Conceição"));
		mvc.perform(get("/api/crediario/familias").session(sessao))
				.andExpect(jsonPath("$.length()").value(2));
	}

	@Test
	void validaENaoEncontra() throws Exception {
		enviar("/api/crediario/familias", "{\"nome\": \" \"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.campos.nome").value("Informe o nome da família."));
		enviar("/api/crediario/familias", "{\"nome\": \"Família X\", \"clientes\": [999999]}")
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.mensagem").value("Cliente não encontrada."));
		mvc.perform(get("/api/crediario/familias/999999").session(sessao))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.mensagem").value("Família não encontrada."));
	}

}
