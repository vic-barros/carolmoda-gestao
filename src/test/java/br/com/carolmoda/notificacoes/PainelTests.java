package br.com.carolmoda.notificacoes;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

import br.com.carolmoda.TesteDeApi;
import com.jayway.jsonpath.JsonPath;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PainelTests extends TesteDeApi {

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	EntityManager em;

	LocalDate hoje = LocalDate.now();
	long maria;
	long joana;

	@BeforeEach
	void preparar() throws Exception {
		enviar("/api/caixa/abrir", "{\"trocoInicial\": 0}").andExpect(status().isCreated());
		maria = cadastrar("Maria das Dores", "79998124410");
		joana = cadastrar("Joana Silva", "79993334444");
	}

	ResultActions enviar(String rota, String json) throws Exception {
		return mvc.perform(post(rota).session(sessao).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json));
	}

	long id(ResultActions r, String caminho) throws Exception {
		return ((Number) JsonPath.read(r.andReturn().getResponse().getContentAsString(), caminho)).longValue();
	}

	long cadastrar(String nome, String telefone) throws Exception {
		return id(enviar("/api/clientes", "{\"nome\": \"%s\", \"telefone\": \"%s\"}".formatted(nome, telefone))
				.andExpect(status().isCreated()), "$.id");
	}

	/** Conta de uma parcela; devolve o id da parcela, com o vencimento trocado no banco. */
	long parcelaVencendoEm(long cliente, String valor, LocalDate vencimento) throws Exception {
		long conta = id(enviar("/api/vendas", """
				{"valorTotal": %s, "clienteId": %d, "pagamentos": [{"forma": "CREDIARIO", "valor": %s}],
				 "crediario": {"parcelas": 1}}""".formatted(valor, cliente, valor)).andExpect(status().isCreated()),
				"$.crediario.id");
		em.flush();
		jdbc.update("update parcela set vencimento = ? where conta_id = ?", vencimento, conta);
		em.clear();
		return jdbc.queryForObject("select id from parcela where conta_id = ?", Long.class, conta);
	}

	@Test
	void separaVencidasVencemHojeEAVencer() throws Exception {
		parcelaVencendoEm(maria, "100", hoje.minusDays(10));
		parcelaVencendoEm(joana, "50", hoje.minusDays(2));
		parcelaVencendoEm(maria, "70", hoje);
		parcelaVencendoEm(joana, "30", hoje.plusDays(3));
		parcelaVencendoEm(joana, "999", hoje.plusDays(4));

		mvc.perform(get("/api/notificacoes/painel").session(sessao))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.diasDeAntecedencia").value(3))
				.andExpect(jsonPath("$.vencidas.length()").value(2))
				.andExpect(jsonPath("$.vencidas[0].nomeDaCliente").value("Maria das Dores"))
				.andExpect(jsonPath("$.vencidas[0].diasDeAtraso").value(10))
				.andExpect(jsonPath("$.vencemHoje.length()").value(1))
				.andExpect(jsonPath("$.vencemHoje[0].diasParaVencer").value(0))
				.andExpect(jsonPath("$.aVencer.length()").value(1))
				.andExpect(jsonPath("$.aVencer[0].diasParaVencer").value(3))
				.andExpect(jsonPath("$.totalVencido").value(150.00))
				.andExpect(jsonPath("$.totalVenceHoje").value(70.00))
				.andExpect(jsonPath("$.totalAVencer").value(30.00))
				.andExpect(jsonPath("$.contador.total").value(4));

		mvc.perform(get("/api/notificacoes/contador").session(sessao))
				.andExpect(jsonPath("$.total").value(4))
				.andExpect(jsonPath("$.vencidas").value(2))
				.andExpect(jsonPath("$.vencemHoje").value(1))
				.andExpect(jsonPath("$.aVencer").value(1));
	}

	@Test
	void lembreteVemProntoComOModeloDaLoja() throws Exception {
		LocalDate venceu = hoje.minusDays(5);
		parcelaVencendoEm(maria, "89.90", venceu);
		String data = venceu.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));

		mvc.perform(get("/api/notificacoes/painel").session(sessao))
				.andExpect(jsonPath("$.vencidas[0].mensagem").value("Olá, Maria! Aqui é da Carol Moda. Sua parcela de R$ 89,90 "
						+ "venceu em " + data + ". Quando puder, passe na loja para acertar. Obrigada!"))
				.andExpect(jsonPath("$.vencidas[0].linkWhatsApp")
						.value(startsWith("https://wa.me/5579998124410?text=Ol%C3%A1%2C%20Maria%21")));
	}

	@Test
	void antecedenciaVemDasConfiguracoes() throws Exception {
		parcelaVencendoEm(joana, "30", hoje.plusDays(5));
		mvc.perform(get("/api/notificacoes/contador").session(sessao)).andExpect(jsonPath("$.total").value(0));

		em.flush();
		jdbc.update("update configuracao_loja set dias_de_antecedencia = 7 where id = 1");
		em.clear();
		mvc.perform(get("/api/notificacoes/painel").session(sessao))
				.andExpect(jsonPath("$.diasDeAntecedencia").value(7))
				.andExpect(jsonPath("$.aVencer.length()").value(1));
	}

	@Test
	void parcelaPagaSaiDoPainel() throws Exception {
		parcelaVencendoEm(maria, "100", hoje.minusDays(1));
		enviar("/api/crediario/clientes/%d/recebimentos".formatted(maria), "{\"valor\": 100, \"forma\": \"DINHEIRO\"}")
				.andExpect(status().isCreated());
		mvc.perform(get("/api/notificacoes/contador").session(sessao)).andExpect(jsonPath("$.total").value(0));
	}

	@Test
	void registraOLembreteEnviado() throws Exception {
		long parcela = parcelaVencendoEm(maria, "100", hoje.minusDays(1));
		mvc.perform(get("/api/notificacoes/painel").session(sessao))
				.andExpect(jsonPath("$.vencidas[0].ultimoLembreteEm").doesNotExist());

		enviar("/api/notificacoes/lembretes/parcelas/" + parcela, "")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.parcelaId").value(parcela))
				.andExpect(jsonPath("$.enviadoPor").value(idUsuaria));

		mvc.perform(get("/api/notificacoes/painel").session(sessao))
				.andExpect(jsonPath("$.vencidas[0].ultimoLembreteEm").exists());

		enviar("/api/notificacoes/lembretes/parcelas/999999", "")
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.mensagem").value("Parcela não encontrada."));
	}

}
