package br.com.carolmoda;

import java.time.LocalDate;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Guarda contra o problema N+1: o número de consultas de cada tela não pode crescer com a quantidade de registros.
 * Cada teste mede a tela com poucos registros, acrescenta mais e mede de novo: o número tem que ser o mesmo.
 */
@TestPropertySource(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
class ConsultasPorTelaTests extends TesteDeApi {

	@Autowired
	EntityManager em;

	@Autowired
	EntityManagerFactory emf;

	@Autowired
	JdbcTemplate jdbc;

	Statistics estatisticas;
	LocalDate hoje = LocalDate.now();
	int telefone = 10000;

	@BeforeEach
	void prepararEstatisticas() throws Exception {
		estatisticas = emf.unwrap(SessionFactory.class).getStatistics();
		enviar("/api/caixa/abrir", "{\"trocoInicial\": 100}").andExpect(status().isCreated());
	}

	@Test
	void movimentoDetalhadoNaoCresceComOsDiasNemComAsVendas() throws Exception {
		String rota = "/api/relatorios/movimento/detalhado?de=%s&ate=%s".formatted(hoje.minusDays(30), hoje);
		umDiaDeMovimento(hoje.minusDays(1));
		long antes = consultas(rota);
		for (int d = 2; d <= 12; d++) {
			umDiaDeMovimento(hoje.minusDays(d));
		}
		assertThat(consultas(rota)).isEqualTo(antes);
	}

	@Test
	void vendasDoDiaNaoCrescemComAsVendas() throws Exception {
		long maria = cliente();
		vender("100", "DINHEIRO");
		venderNoCrediario(maria, "90");
		long antes = consultas("/api/vendas");
		for (int i = 0; i < 6; i++) {
			vender("50", "PIX_CNPJ");
			venderNoCrediario(cliente(), "120");
		}
		assertThat(consultas("/api/vendas")).isEqualTo(antes);
		assertThat(consultas("/api/caixa/atual")).isEqualTo(consultasDepoisDeMais("/api/caixa/atual"));
	}

	@Test
	void listaDeClientesNaoCresceComAsClientes() throws Exception {
		venderNoCrediario(cliente(), "100");
		long antes = consultas("/api/clientes/lista");
		for (int i = 0; i < 8; i++) {
			venderNoCrediario(cliente(), "80");
		}
		assertThat(consultas("/api/clientes/lista")).isEqualTo(antes);
	}

	@Test
	void fichasDeFamiliaNaoCrescemComAsFamilias() throws Exception {
		familia(2);
		long antes = consultas("/api/crediario/familias");
		for (int i = 0; i < 5; i++) {
			familia(3);
		}
		assertThat(consultas("/api/crediario/familias")).isEqualTo(antes);
	}

	@Test
	void extratoNaoCresceComOsPagamentos() throws Exception {
		long maria = cliente();
		venderNoCrediario(maria, "900");
		receber(maria, "10");
		String rota = "/api/crediario/clientes/%d/extrato".formatted(maria);
		long antes = consultas(rota);
		for (int i = 0; i < 6; i++) {
			venderNoCrediario(maria, "60");
			receber(maria, "15");
		}
		assertThat(consultas(rota)).isEqualTo(antes);
	}

	// ----- apoio

	/** Consultas (instruções preparadas) que a rota fez, sem nada em cache da etapa anterior. */
	long consultas(String rota) throws Exception {
		em.flush();
		em.clear();
		estatisticas.clear();
		mvc.perform(get(rota).session(sessao)).andExpect(status().isOk());
		return estatisticas.getPrepareStatementCount();
	}

	/** Mede a rota depois de mais três vendas. */
	long consultasDepoisDeMais(String rota) throws Exception {
		for (int i = 0; i < 3; i++) {
			vender("40", "DEBITO");
		}
		return consultas(rota);
	}

	/** Vendas, um pagamento de crediário e uma sangria, movidos para o dia informado. */
	void umDiaDeMovimento(LocalDate dia) throws Exception {
		long maria = cliente();
		long venda1 = vender("100", "DINHEIRO");
		long venda2 = id(enviar("/api/vendas", """
				{"valorTotal": 150, "clienteId": %d, "pagamentos": [{"forma": "DEBITO", "valor": 50},
				 {"forma": "CREDIARIO", "valor": 100}], "crediario": {"parcelas": 2}}""".formatted(maria))
				.andExpect(status().isCreated()), "$.id");
		long recebimento = receber(maria, "20");
		enviar("/api/caixa/sangria", "{\"valor\": 30, \"motivo\": \"Depósito\"}").andExpect(status().isOk());
		em.flush();
		var meioDia = dia.atTime(12, 0);
		jdbc.update("update venda set registrada_em = ? where id in (?, ?)", meioDia, venda1, venda2);
		jdbc.update("update recebimento_crediario set recebido_em = ? where id = ?", meioDia, recebimento);
		jdbc.update("update movimento_caixa set registrado_em = ? where registrado_em >= ?", meioDia, hoje.atStartOfDay());
		em.clear();
	}

	ResultActions enviar(String rota, String json) throws Exception {
		return mvc.perform(post(rota).session(sessao).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json));
	}

	long id(ResultActions r, String caminho) throws Exception {
		return ((Number) JsonPath.read(r.andReturn().getResponse().getContentAsString(), caminho)).longValue();
	}

	long cliente() throws Exception {
		telefone++;
		return id(enviar("/api/clientes", "{\"nome\": \"Cliente %d\", \"telefone\": \"7999%07d\"}".formatted(telefone, telefone))
				.andExpect(status().isCreated()), "$.id");
	}

	long vender(String valor, String forma) throws Exception {
		return id(enviar("/api/vendas", "{\"valorTotal\": %s, \"pagamentos\": [{\"forma\": \"%s\", \"valor\": %s}]}"
				.formatted(valor, forma, valor)).andExpect(status().isCreated()), "$.id");
	}

	void venderNoCrediario(long cliente, String valor) throws Exception {
		enviar("/api/vendas", """
				{"valorTotal": %s, "clienteId": %d, "pagamentos": [{"forma": "CREDIARIO", "valor": %s}], "crediario": {"parcelas": 3}}"""
				.formatted(valor, cliente, valor)).andExpect(status().isCreated());
	}

	long receber(long cliente, String valor) throws Exception {
		return id(enviar("/api/crediario/clientes/%d/recebimentos".formatted(cliente),
				"{\"valor\": %s, \"forma\": \"PIX_CNPJ\"}".formatted(valor)).andExpect(status().isCreated()), "$.id");
	}

	void familia(int membros) throws Exception {
		StringBuilder ids = new StringBuilder();
		for (int i = 0; i < membros; i++) {
			long c = cliente();
			venderNoCrediario(c, "70");
			ids.append(i == 0 ? "" : ",").append(c);
		}
		enviar("/api/crediario/familias", "{\"nome\": \"Família %d\", \"clientes\": [%s]}".formatted(telefone, ids))
				.andExpect(status().isCreated());
	}

}
