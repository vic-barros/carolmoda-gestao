package br.com.carolmoda;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Base dos testes que rodam como na loja: cada requisição grava de verdade, sem a transação de teste em volta.
 * Pegam o que os testes comuns escondem (acesso LAZY fora de transação, duas operações ao mesmo tempo).
 * Antes e depois de cada teste o banco volta a ficar vazio, como os outros testes esperam.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class TesteSemTransacao {

	protected static final String LOGIN = "sem-transacao";

	@Autowired
	protected MockMvc mvc;

	@Autowired
	protected UsuarioService usuarios;

	@Autowired
	protected JdbcTemplate jdbc;

	@Autowired
	protected RelogioDeTeste relogio;

	protected MockHttpSession sessao;
	private int telefone = 20000;

	@BeforeEach
	void logarEAbrirCaixa() throws Exception {
		limpar();
		usuarios.criar("Teste sem transação", LOGIN, "senha123");
		sessao = logar(LOGIN);
		status(enviar("/api/caixa/abrir", "{\"trocoInicial\": 1000}"), 201);
	}

	/** Só a configuração da loja (da migração V9) fica; o resto volta a ficar vazio. */
	@AfterEach
	void limpar() {
		relogio.voltarAoNormal();
		jdbc.execute("""
				TRUNCATE abatimento, backup_realizado, conferencia_caixa, conta_crediario, credito_cliente, devolucao,
				estorno_recebimento, familia, importacao, lembrete_enviado, movimento_caixa, pagamento_venda, parcela,
				recebimento_crediario, sessao_caixa, venda, cliente""");
		jdbc.update("DELETE FROM usuario WHERE login = ? OR login LIKE 'dona-%'", LOGIN);
	}

	protected MockHttpSession logar(String login) throws Exception {
		return (MockHttpSession) mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"login\":\"" + login + "\",\"senha\":\"senha123\"}")).andReturn().getRequest().getSession(false);
	}

	protected MvcResult enviar(String rota, String json) throws Exception {
		return mvc.perform(post(rota).session(sessao).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json))
				.andReturn();
	}

	protected static int codigo(MvcResult r) {
		return r.getResponse().getStatus();
	}

	protected static MvcResult status(MvcResult r, int esperado) throws Exception {
		assertThat(r.getResponse().getStatus()).as(r.getResponse().getContentAsString()).isEqualTo(esperado);
		return r;
	}

	protected static long id(MvcResult r) throws Exception {
		return ((Number) JsonPath.read(r.getResponse().getContentAsString(), "$.id")).longValue();
	}

	protected long cliente() throws Exception {
		telefone++;
		return id(status(enviar("/api/clientes", "{\"nome\": \"Cliente %d\", \"telefone\": \"7999%07d\"}"
				.formatted(telefone, telefone)), 201));
	}

	protected long vender(long cliente, String valor, String forma) throws Exception {
		return id(status(enviar("/api/vendas", "{\"valorTotal\": %s, \"clienteId\": %d, \"pagamentos\": [{\"forma\": \"%s\", \"valor\": %s}]}"
				.formatted(valor, cliente, forma, valor)), 201));
	}

	protected long venderNoCrediario(long cliente, String valor) throws Exception {
		return id(status(enviar("/api/vendas", """
				{"valorTotal": %s, "clienteId": %d, "pagamentos": [{"forma": "CREDIARIO", "valor": %s}], "crediario": {"parcelas": 2}}"""
				.formatted(valor, cliente, valor)), 201));
	}

}
