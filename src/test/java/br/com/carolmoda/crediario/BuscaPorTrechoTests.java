package br.com.carolmoda.crediario;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import br.com.carolmoda.TesteDeApi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * A busca por trecho (cliente por nome, CPF ou telefone; família por nome) tem índices do pg_trgm que servem para
 * o texto em qualquer posição. Quem decide usar o índice é o PostgreSQL: com poucos cadastros, ler a tabela inteira
 * é mais rápido. Por isso, para ver se o índice <b>serve</b> para cada consulta, o teste desliga a leitura sequencial
 * só dentro da própria transação ({@code SET LOCAL}) e confere o plano.
 */
class BuscaPorTrechoTests extends TesteDeApi {

	@Autowired
	JdbcTemplate jdbc;

	@BeforeEach
	void muitosCadastros() {
		jdbc.update("""
				INSERT INTO cliente (nome, nome_busca, cpf, telefone, criado_em, criado_por)
				SELECT 'Cliente ' || n, 'cliente ' || n || CASE WHEN n % 100 = 0 THEN ' rosario' ELSE ' silva' END,
				       lpad((10000000000 + n)::text, 11, '0'),
				       '7999' || lpad(n::text, 7, '0'), now(), ?
				FROM generate_series(1, 5000) n""", idUsuaria);
		jdbc.update("""
				INSERT INTO familia (nome, nome_busca, criada_em, criada_por)
				SELECT 'Família ' || n, 'familia ' || n || ' ramo' || (n % 53), now(), ? FROM generate_series(1, 2000) n""",
				idUsuaria);
		// estatísticas novas: sem isso, o plano dependeria do que os outros testes deixaram nas tabelas
		jdbc.execute("ANALYZE cliente");
		jdbc.execute("ANALYZE familia");
		jdbc.execute("SET LOCAL enable_seqscan = off");
	}

	@Test
	void extensaoEIndicesExistem() {
		List<String> indices = jdbc.queryForList(
				"SELECT indexname FROM pg_indexes WHERE indexname LIKE '%\\_trecho' ORDER BY indexname", String.class);
		assertThat(indices).containsExactly("ix_cliente_cpf_trecho", "ix_cliente_nome_busca_trecho",
				"ix_cliente_telefone_trecho", "ix_familia_nome_busca_trecho");
	}

	@Test
	void buscaDeClientePorTrechoDoNomeUsaOIndice() {
		// mesmo formato da consulta do ClienteRepository.buscar, com o termo já sem acento
		assertThat(plano("""
				SELECT * FROM cliente c
				WHERE c.ativo = true AND (c.nome_busca LIKE '%' || 'rosario' || '%')""")).contains("ix_cliente_nome_busca_trecho");
	}

	@Test
	void buscaPorDigitosUsaOsIndicesDoNomeDoCpfEDoTelefone() {
		String plano = plano("""
				SELECT * FROM cliente c
				WHERE c.ativo = true
				  AND (c.nome_busca LIKE '%' || '0004321' || '%'
				       OR (c.cpf LIKE '%' || '0004321' || '%' OR c.telefone LIKE '%' || '0004321' || '%'))""");
		assertThat(plano).contains("ix_cliente_nome_busca_trecho", "ix_cliente_cpf_trecho", "ix_cliente_telefone_trecho");
	}

	@Test
	void buscaDeFamiliaPorTrechoUsaOIndice() {
		// Com o ORDER BY, percorrer o índice comum já em ordem às vezes sai mais barato com 2 mil famílias, e a escolha
		// é legítima. Aqui interessa saber se o índice de trecho serve para o filtro: desliga também a varredura ordenada.
		jdbc.execute("SET LOCAL enable_indexscan = off");
		assertThat(plano("SELECT * FROM familia f WHERE f.nome_busca LIKE '%' || 'ramo17' || '%' ORDER BY f.nome_busca"))
				.contains("ix_familia_nome_busca_trecho");
	}

	@Test
	void resultadoDaTelaContinuaOMesmo() throws Exception {
		mvc.perform(get("/api/clientes?busca=ROSÁRIO&tamanho=100").session(sessao))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.total").value(50));
		mvc.perform(get("/api/clientes?busca=79990004321").session(sessao))
				.andExpect(jsonPath("$.itens[0].nome").value("Cliente 4321"));
	}

	private String plano(String sql) {
		return String.join("\n", jdbc.queryForList("EXPLAIN " + sql, String.class));
	}

}
