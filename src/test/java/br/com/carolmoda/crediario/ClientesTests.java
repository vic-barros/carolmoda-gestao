package br.com.carolmoda.crediario;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

import br.com.carolmoda.TesteDeApi;
import br.com.carolmoda.shared.exception.ConflitoDeEdicaoException;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ClientesTests extends TesteDeApi {

	// CPFs válidos gerados só para teste
	static final String CPF_JOSEFA = "529.982.247-25";
	static final String CPF_MARIA = "111.444.777-35";

	@Autowired
	JdbcTemplate jdbc;

	ResultActions cadastrar(String json) throws Exception {
		return mvc.perform(post("/api/clientes").session(sessao).with(csrf())
				.contentType(MediaType.APPLICATION_JSON).content(json));
	}

	Long cadastrarJosefa() throws Exception {
		String resposta = cadastrar("""
				{"nome":"Josefa  Oliveira","cpf":"%s","telefone":"(79) 99812-4410",
				 "endereco":"Rua A, 10, Siqueira Campos","observacoes":"Prefere pagar no Pix"}
				""".formatted(CPF_JOSEFA))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		return Long.valueOf(resposta.replaceAll(".*\"id\":(\\d+).*", "$1"));
	}

	@Test
	void cadastraGuardandoCpfETelefoneSoComDigitos() throws Exception {
		cadastrar("""
				{"nome":"Josefa  Oliveira","cpf":"%s","telefone":"(79) 99812-4410"}
				""".formatted(CPF_JOSEFA))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.nome").value("Josefa Oliveira"))
				.andExpect(jsonPath("$.cpf").value("52998224725"))
				.andExpect(jsonPath("$.telefone").value("79998124410"))
				.andExpect(jsonPath("$.ativo").value(true));
	}

	@Test
	void registraQuemCadastrou() throws Exception {
		Long id = cadastrarJosefa();
		Long criadoPor = jdbc.queryForObject("select criado_por from cliente where id = ?", Long.class, id);
		org.assertj.core.api.Assertions.assertThat(criadoPor).isEqualTo(idUsuaria);
	}

	@Test
	void cpfEhOpcional() throws Exception {
		cadastrar("""
				{"nome":"Rita de Cássia","cpf":"","telefone":"79996032281"}
				""").andExpect(status().isCreated())
				.andExpect(jsonPath("$.cpf").doesNotExist());
	}

	@Test
	void recusaCpfInvalido() throws Exception {
		cadastrar("""
				{"nome":"Rita","cpf":"123.456.789-00","telefone":"79996032281"}
				""").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.campos.cpf").value("CPF inválido."));
	}

	@Test
	void recusaCpfRepetido() throws Exception {
		cadastrarJosefa();
		cadastrar("""
				{"nome":"Outra Pessoa","cpf":"52998224725","telefone":"79999990000"}
				""").andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Já existe uma cliente cadastrada com este CPF."));
	}

	@Test
	void exigeTelefoneComDdd() throws Exception {
		cadastrar("""
				{"nome":"Rita","telefone":"99603-2281"}
				""").andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Informe o telefone com DDD, por exemplo (79) 99812-4410."));
	}

	@Test
	void exigeNomeETelefone() throws Exception {
		cadastrar("{\"nome\":\"\",\"telefone\":\"\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.campos.nome").value("Informe o nome."))
				.andExpect(jsonPath("$.campos.telefone").value("Informe o telefone."));
	}

	@Test
	void buscaPorNomeSemPrecisarDeAcento() throws Exception {
		cadastrar("""
				{"nome":"José Augusto","telefone":"79988450137"}
				""").andExpect(status().isCreated());
		cadastrarJosefa();

		mvc.perform(get("/api/clientes").param("busca", "jose aug").session(sessao))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.total").value(1))
				.andExpect(jsonPath("$.itens[0].nome").value("José Augusto"));

		// "jose" também está dentro de "Josefa": a busca é por parte do nome
		mvc.perform(get("/api/clientes").param("busca", "JOSÉ").session(sessao))
				.andExpect(jsonPath("$.total").value(2));
	}

	@Test
	void buscaPorTelefoneOuCpf() throws Exception {
		cadastrarJosefa();
		cadastrar("""
				{"nome":"Maria José Santos","cpf":"%s","telefone":"79988450137"}
				""".formatted(CPF_MARIA)).andExpect(status().isCreated());

		mvc.perform(get("/api/clientes").param("busca", "9981-2441").session(sessao))
				.andExpect(jsonPath("$.itens", hasSize(1)))
				.andExpect(jsonPath("$.itens[0].nome").value("Josefa Oliveira"));

		mvc.perform(get("/api/clientes").param("busca", "111.444").session(sessao))
				.andExpect(jsonPath("$.itens", hasSize(1)))
				.andExpect(jsonPath("$.itens[0].nome").value("Maria José Santos"));
	}

	@Test
	void listaEmOrdemAlfabeticaSemTermo() throws Exception {
		cadastrarJosefa();
		cadastrar("""
				{"nome":"Ana Paula Lima","telefone":"79987103364"}
				""").andExpect(status().isCreated());

		mvc.perform(get("/api/clientes").session(sessao))
				.andExpect(jsonPath("$.itens[0].nome").value("Ana Paula Lima"))
				.andExpect(jsonPath("$.itens[1].nome").value("Josefa Oliveira"));
	}

	@Test
	void atualizaEDetectaCpfDeOutraCliente() throws Exception {
		Long idJosefa = cadastrarJosefa();
		cadastrar("""
				{"nome":"Maria José Santos","cpf":"%s","telefone":"79988450137"}
				""".formatted(CPF_MARIA)).andExpect(status().isCreated());

		mvc.perform(put("/api/clientes/{id}", idJosefa).session(sessao).with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"nome\":\"Josefa Oliveira Santos\",\"cpf\":\"%s\",\"telefone\":\"79998124410\"}"
						.formatted(CPF_JOSEFA)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.nome").value("Josefa Oliveira Santos"));

		mvc.perform(put("/api/clientes/{id}", idJosefa).session(sessao).with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"nome\":\"Josefa\",\"cpf\":\"%s\",\"telefone\":\"79998124410\"}".formatted(CPF_MARIA)))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Já existe outra cliente cadastrada com este CPF."));
	}

	@Test
	void inativadaSaiDaBuscaPadraoMasContinuaNoHistorico() throws Exception {
		Long id = cadastrarJosefa();

		mvc.perform(post("/api/clientes/{id}/inativar", id).session(sessao).with(csrf()))
				.andExpect(status().isNoContent());

		mvc.perform(get("/api/clientes").param("busca", "josefa").session(sessao))
				.andExpect(jsonPath("$.total").value(0));
		mvc.perform(get("/api/clientes").param("busca", "josefa").param("incluirInativas", "true").session(sessao))
				.andExpect(jsonPath("$.total").value(1))
				.andExpect(jsonPath("$.itens[0].ativo").value(false));

		mvc.perform(post("/api/clientes/{id}/reativar", id).session(sessao).with(csrf()))
				.andExpect(status().isNoContent());
		mvc.perform(get("/api/clientes/{id}", id).session(sessao))
				.andExpect(jsonPath("$.ativo").value(true));
	}

	@Test
	void edicaoComVersaoVelhaNaoApagaAlteracaoDeOutraPessoa() throws Exception {
		Long id = cadastrarJosefa();
		mvc.perform(get("/api/clientes/{id}", id).session(sessao)).andExpect(jsonPath("$.versao").value(0));

		// a primeira tela salva a partir da versão 0 e a versão sobe
		mvc.perform(put("/api/clientes/{id}", id).session(sessao).with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"nome\":\"Josefa A\",\"telefone\":\"79998124410\",\"versao\":0}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.versao").value(1));
		// a segunda tela também tinha carregado a versão 0: é avisada e não grava
		mvc.perform(put("/api/clientes/{id}", id).session(sessao).with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"nome\":\"Josefa B\",\"telefone\":\"79998124410\",\"versao\":0}"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.mensagem").value(ConflitoDeEdicaoException.MENSAGEM));
		mvc.perform(get("/api/clientes/{id}", id).session(sessao)).andExpect(jsonPath("$.nome").value("Josefa A"));
	}

	@Test
	void inativarDepoisDeAbrirAEdicaoAvisaQuemSalvaComAVersaoVelha() throws Exception {
		Long id = cadastrarJosefa();
		mvc.perform(post("/api/clientes/{id}/inativar", id).session(sessao).with(csrf())).andExpect(status().isNoContent());
		mvc.perform(put("/api/clientes/{id}", id).session(sessao).with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"nome\":\"Josefa\",\"telefone\":\"79998124410\",\"versao\":0}"))
				.andExpect(status().isConflict());
		mvc.perform(get("/api/clientes/{id}", id).session(sessao)).andExpect(jsonPath("$.ativo").value(false));
	}

	@Test
	void clienteInexistenteResponde404() throws Exception {
		mvc.perform(get("/api/clientes/{id}", 999999).session(sessao))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.mensagem").value("Cliente não encontrada."));
	}

}
