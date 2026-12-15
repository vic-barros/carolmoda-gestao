package br.com.carolmoda.importacao;

import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import org.dhatim.fastexcel.Workbook;
import org.dhatim.fastexcel.Worksheet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import br.com.carolmoda.TesteDeApi;
import com.jayway.jsonpath.JsonPath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Importação das fichas do crediário em papel (RF37), com dados fictícios. */
class ImportacaoTests extends TesteDeApi {

	static final DateTimeFormatter BR = DateTimeFormatter.ofPattern("dd/MM/yyyy");
	static final String TITULOS = "Nome*;Telefone*;CPF;Endereço;Família;Data da compra*;O que comprou;Valor em aberto*;Vencimento (só se for diferente)";

	@Autowired
	JdbcTemplate jdbc;

	LocalDate hoje = LocalDate.now();

	@BeforeEach
	void abrirCaixa() throws Exception {
		mvc.perform(post("/api/caixa/abrir").session(sessao).with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"trocoInicial\": 100}")).andExpect(status().isCreated());
	}

	String dia(long diasAtras) {
		return hoje.minusDays(diasAtras).format(BR);
	}

	/** CSV como o Excel em português salva: separado por ";" e em Windows-1252. */
	byte[] csv(String... linhas) {
		return String.join("\r\n", linhas).getBytes(Charset.forName("windows-1252"));
	}

	ResultActions conferir(String nome, byte[] bytes) throws Exception {
		return mvc.perform(multipart("/api/importacao/conferencia").file(new MockMultipartFile("arquivo", nome,
				"application/octet-stream", bytes)).session(sessao).with(csrf()));
	}

	ResultActions importar(String nome, byte[] bytes) throws Exception {
		return mvc.perform(multipart("/api/importacao").file(new MockMultipartFile("arquivo", nome,
				"application/octet-stream", bytes)).session(sessao).with(csrf()));
	}

	long contas() {
		return jdbc.queryForObject("select count(*) from conta_crediario", Long.class);
	}

	long novaCliente(String json) throws Exception {
		String r = mvc.perform(post("/api/clientes").session(sessao).with(csrf())
				.contentType(MediaType.APPLICATION_JSON).content(json)).andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(r, "$.id")).longValue();
	}

	@Test
	void confereCsvDoExcelSemGravarNada() throws Exception {
		byte[] arquivo = csv(
				"Crediários em papel;;;;;;;;", // título da planilha, acima dos títulos das colunas
				TITULOS,
				"Maria da Conceição;(79) 99812-4410;529.982.247-25;Rua Laranjeiras, 120;Família Conceição;%s;Vestido e sandália;R$ 180,00;"
						.formatted(dia(50)),
				"Maria da Conceição;79 998124410;;;;%s;Blusa;45,5;%s".formatted(dia(10), hoje.plusDays(20).format(BR)),
				";;;;;;;;", // linha em branco no meio: ignorada
				"Joana Prado;79 3211-4455;;;Família Conceição;%s;;1.250,00;".formatted(dia(3)));

		conferir("fichas.csv", arquivo).andExpect(status().isOk())
				.andExpect(jsonPath("$.podeImportar").value(true))
				.andExpect(jsonPath("$.linhas").value(3))
				.andExpect(jsonPath("$.compras").value(3))
				.andExpect(jsonPath("$.valorTotal").value(1475.50))
				.andExpect(jsonPath("$.valorVencido").value(180.00))
				.andExpect(jsonPath("$.clientesNovas").value(2))
				.andExpect(jsonPath("$.familiasNovas").value(1))
				.andExpect(jsonPath("$.fichas", hasSize(2)))
				.andExpect(jsonPath("$.fichas[0].nome").value("Maria da Conceição"))
				.andExpect(jsonPath("$.fichas[0].telefone").value("79998124410"))
				.andExpect(jsonPath("$.fichas[0].cpf").value("52998224725"))
				.andExpect(jsonPath("$.fichas[0].linhas", hasSize(2)))
				.andExpect(jsonPath("$.fichas[0].valorEmAberto").value(225.50))
				.andExpect(jsonPath("$.fichas[0].familiaNova").value(true))
				.andExpect(jsonPath("$.fichas[0].avisos[0]", containsString("vai ser criada")))
				.andExpect(jsonPath("$.fichas[1].avisos", hasSize(0)));
		assertThat(contas()).isZero();
	}

	@Test
	void apontaOsErrosPorLinhaEColunaENaoImporta() throws Exception {
		byte[] arquivo = csv(TITULOS,
				";79998124410;;;;%s;;100;".formatted(dia(5)),
				"Ana;7999812;123.456.789-00;;;%s;;100;".formatted(dia(5)),
				"Bia;79998124411;;;;%s;;cem reais;".formatted(hoje.plusDays(2).format(BR)),
				"Carla;79998124412;;;;31/02/2026;;0;",
				"Dora;79998124413;;;;%s;;50;%s".formatted(dia(5), dia(10)));

		conferir("erros.csv", arquivo).andExpect(status().isOk())
				.andExpect(jsonPath("$.podeImportar").value(false))
				.andExpect(jsonPath("$.erros[0].linha").value(2))
				.andExpect(jsonPath("$.erros[0].coluna").value("Nome"))
				.andExpect(jsonPath("$.erros[?(@.linha == 3 && @.coluna == 'Telefone')]").exists())
				.andExpect(jsonPath("$.erros[?(@.linha == 3 && @.coluna == 'CPF')]").exists())
				.andExpect(jsonPath("$.erros[?(@.linha == 4 && @.coluna == 'Data da compra')].mensagem").value("A data da compra está no futuro."))
				.andExpect(jsonPath("$.erros[?(@.linha == 4 && @.coluna == 'Valor em aberto')]").exists())
				.andExpect(jsonPath("$.erros[?(@.linha == 5 && @.coluna == 'Data da compra')].mensagem").value("\"31/02/2026\" não é uma data que existe."))
				.andExpect(jsonPath("$.erros[?(@.linha == 5 && @.coluna == 'Valor em aberto')]").exists())
				.andExpect(jsonPath("$.erros[?(@.linha == 6)].mensagem").value("O vencimento está antes da data da compra."));

		importar("erros.csv", arquivo).andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem", containsString("problemas")));
		assertThat(contas()).isZero();
	}

	@Test
	void faltandoColunaAvisaAntesDeOlharAsLinhas() throws Exception {
		conferir("sem-data.csv", csv("Nome;Telefone;Valor", "Ana;79998124410;100"))
				.andExpect(jsonPath("$.podeImportar").value(false))
				.andExpect(jsonPath("$.erros[0].linha").value(nullValue()))
				.andExpect(jsonPath("$.erros[0].mensagem").value("Faltam colunas na planilha: Data da compra."));
	}

	@Test
	void importaExcelComDatasEValoresComoNumero() throws Exception {
		byte[] arquivo = excel(hoje.minusDays(45), hoje.minusDays(2));

		conferir("Crediários em papel.xlsx", arquivo).andExpect(status().isOk())
				.andExpect(jsonPath("$.podeImportar").value(true))
				.andExpect(jsonPath("$.fichas[0].cpf").value("01234567890"));

		String r = importar("Crediários em papel.xlsx", arquivo).andExpect(status().isCreated())
				.andExpect(jsonPath("$.compras").value(2))
				.andExpect(jsonPath("$.clientesNovas").value(1))
				.andExpect(jsonPath("$.valorTotal").value(350.00))
				.andReturn().getResponse().getContentAsString();
		long importacao = ((Number) JsonPath.read(r, "$.id")).longValue();

		long cliente = jdbc.queryForObject("select id from cliente where cpf = '01234567890'", Long.class);
		mvc.perform(get("/api/crediario/clientes/%d/extrato".formatted(cliente)).session(sessao))
				.andExpect(jsonPath("$.saldoDevedor").value(350.00))
				.andExpect(jsonPath("$.totalVencido").value(200.00)) // a compra de 45 dias atrás venceu (30 dias depois)
				.andExpect(jsonPath("$.cliente.observacoes", containsString("importação")))
				.andExpect(jsonPath("$.contas[0].origem").value("PAPEL"))
				.andExpect(jsonPath("$.contas[0].vendaId").value(nullValue()))
				.andExpect(jsonPath("$.contas[0].dataDaCompra").value(hoje.minusDays(45).toString()))
				.andExpect(jsonPath("$.contas[0].descricao").value("Conjunto fitness"))
				.andExpect(jsonPath("$.contas[0].parcelas[0].situacao").value("VENCIDA"))
				.andExpect(jsonPath("$.contas[1].parcelas[0].vencimento").value(hoje.minusDays(2).plusMonths(1).toString()));
		assertThat(jdbc.queryForObject("select count(*) from conta_crediario where importacao_id = ?", Long.class,
				importacao)).isEqualTo(2);

		// A mesma planilha de novo: recusada na conferência.
		conferir("copia.xlsx", arquivo).andExpect(jsonPath("$.podeImportar").value(false))
				.andExpect(jsonPath("$.erros[0].mensagem", containsString("já foi importada")));
	}

	byte[] excel(LocalDate primeira, LocalDate segunda) throws Exception {
		ByteArrayOutputStream saida = new ByteArrayOutputStream();
		try (Workbook wb = new Workbook(saida, "teste", "1.0")) {
			Worksheet ws = wb.newWorksheet("Crediários em papel");
			String[] titulos = TITULOS.split(";");
			for (int c = 0; c < titulos.length; c++) {
				ws.value(0, c, titulos[c]);
			}
			// Telefone e CPF digitados como número: o CPF perde o zero da frente.
			ws.value(1, 0, "Luana Batista");
			ws.value(1, 1, 79998124420L);
			ws.value(1, 2, 1234567890L);
			ws.value(1, 5, primeira);
			ws.style(1, 5).format("dd/mm/yyyy").set();
			ws.value(1, 6, "Conjunto fitness");
			ws.value(1, 7, 200);
			ws.value(1, 8, primeira.plusDays(30));
			ws.value(2, 0, "Luana Batista");
			ws.value(2, 1, 79998124420L);
			ws.value(2, 5, segunda);
			ws.value(2, 7, 149.9 + 0.1); // 150.00000000000003 no ponto flutuante
		}
		return saida.toByteArray();
	}

	@Test
	void noExcelOErroApontaALinhaComoOExcelMostra() throws Exception {
		ByteArrayOutputStream saida = new ByteArrayOutputStream();
		try (Workbook wb = new Workbook(saida, "teste", "1.0")) {
			Worksheet ws = wb.newWorksheet("Fichas");
			ws.value(0, 0, "Crediários em papel"); // linha 1: título
			String[] titulos = TITULOS.split(";");
			for (int c = 0; c < titulos.length; c++) {
				ws.value(2, c, titulos[c]); // linha 3: títulos (linha 2 em branco)
			}
			ws.value(3, 0, "Ana");
			ws.value(3, 1, "7999");
			ws.value(3, 5, hoje.minusDays(1));
			ws.value(3, 7, 10);
		}
		conferir("linhas.xlsx", saida.toByteArray())
				.andExpect(jsonPath("$.erros[0].linha").value(4))
				.andExpect(jsonPath("$.erros[0].coluna").value("Telefone"));
	}

	@Test
	void comprasVaoParaQuemJaEstaCadastrada() throws Exception {
		long peloTelefone = novaCliente("{\"nome\": \"Rita de Cássia\", \"telefone\": \"79998124430\"}");
		long peloCpf = novaCliente("{\"nome\": \"Sônia M. Lima\", \"telefone\": \"79998124431\", \"cpf\": \"11144477735\"}");
		novaCliente("{\"nome\": \"Helena Souza\", \"telefone\": \"79998124432\"}");

		byte[] arquivo = csv(TITULOS,
				"RITA DE CASSIA;79998124430;;;;%s;;80;".formatted(dia(20)), // mesmo nome (sem acento) e telefone
				"Sônia Maria Lima;79911112222;111.444.777-35;;;%s;;90;".formatted(dia(20)), // mesmo CPF
				"Paula Souza;79998124432;;;;%s;;70;".formatted(dia(20))); // telefone da Helena, outra pessoa

		conferir("existentes.csv", arquivo).andExpect(jsonPath("$.podeImportar").value(true))
				.andExpect(jsonPath("$.clientesExistentes").value(2))
				.andExpect(jsonPath("$.clientesNovas").value(1))
				.andExpect(jsonPath("$.fichas[0].clienteId").value(peloTelefone))
				.andExpect(jsonPath("$.fichas[1].clienteId").value(peloCpf))
				.andExpect(jsonPath("$.fichas[1].avisos[0]", containsString("Sônia M. Lima")))
				.andExpect(jsonPath("$.fichas[2].clienteId").value(nullValue()))
				.andExpect(jsonPath("$.fichas[2].avisos[0]", containsString("Helena Souza")));

		importar("existentes.csv", arquivo).andExpect(status().isCreated());
		assertThat(jdbc.queryForObject("select count(*) from cliente", Long.class)).isEqualTo(4);

		// Outra planilha com a mesma compra da Rita (mesmo dia e valor): não entra de novo.
		conferir("de-novo.csv", csv(TITULOS, "Rita de Cássia;79998124430;;;;%s;;80,00;".formatted(dia(20)), ""))
				.andExpect(jsonPath("$.podeImportar").value(false))
				.andExpect(jsonPath("$.erros[0].linha").value(2))
				.andExpect(jsonPath("$.erros[0].mensagem", containsString("já foi importada para Rita de Cássia")));
	}

	@Test
	void mesmaClienteComDoisCpfsOuDuasFamiliasEhErro() throws Exception {
		conferir("conflito.csv", csv(TITULOS,
				"Ana Lima;79998124440;529.982.247-25;;Família Lima;%s;;10;".formatted(dia(5)),
				"Ana Lima;79998124440;111.444.777-35;;;%s;;10;".formatted(dia(4)),
				"Ana Lima;79998124440;;;Família Souza;%s;;10;".formatted(dia(3)),
				"Bruna Lima;79998124441;529.982.247-25;;;%s;;10;".formatted(dia(3))))
				.andExpect(jsonPath("$.podeImportar").value(false))
				.andExpect(jsonPath("$.erros[?(@.linha == 3)].mensagem").value("Esta cliente está na linha 2 com outro CPF."))
				.andExpect(jsonPath("$.erros[?(@.linha == 4)].mensagem")
						.value("Esta cliente está na linha 2 em outra família (\"Família Lima\")."))
				.andExpect(jsonPath("$.erros[?(@.linha == 5)].mensagem")
						.value("Este CPF já está na linha 2, com outro nome ou telefone."));
	}

	@Test
	void pagamentoAbateACompraImportadaEReciboMostraADataDaFicha() throws Exception {
		importar("fichas.csv", csv(TITULOS, "Vera Lúcia;79998124450;;;;%s;;120;".formatted(dia(40))))
				.andExpect(status().isCreated());
		long cliente = jdbc.queryForObject("select id from cliente where telefone = '79998124450'", Long.class);

		String r = mvc.perform(post("/api/crediario/clientes/%d/recebimentos".formatted(cliente)).session(sessao)
				.with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"valor\": 50, \"forma\": \"PIX_CNPJ\"}"))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		long recebimento = ((Number) JsonPath.read(r, "$.id")).longValue();

		mvc.perform(get("/api/crediario/recebimentos/%d/recibo".formatted(recebimento)).session(sessao))
				.andExpect(jsonPath("$.abatimentos[0].dataDaCompra").value(hoje.minusDays(40).toString()))
				.andExpect(jsonPath("$.saldoDevedor").value(70.00));
		mvc.perform(get("/api/importacao").session(sessao))
				.andExpect(jsonPath("$[0].arquivo").value("fichas.csv"))
				.andExpect(jsonPath("$[0].compras").value(1));
	}

	@Test
	void csvEmUtf8ComVirgulaTambemServe() throws Exception {
		String texto = "﻿Nome,Telefone,Data da compra,Valor em aberto\n\"Conceição, Maria\",79998124460,%s,\"1.234,56\"\n"
				.formatted(hoje.minusDays(3).toString());
		conferir("utf8.csv", texto.getBytes(StandardCharsets.UTF_8))
				.andExpect(jsonPath("$.podeImportar").value(true))
				.andExpect(jsonPath("$.fichas[0].nome").value("Conceição, Maria"))
				.andExpect(jsonPath("$.valorTotal").value(1234.56));
	}

	@Test
	void planilhaModeloVoltaParaAConferenciaSemErroDeTitulo() throws Exception {
		byte[] modelo = mvc.perform(get("/api/importacao/modelo.xlsx").session(sessao)).andExpect(status().isOk())
				.andReturn().getResponse().getContentAsByteArray();
		// Vazia: os títulos são achados, só falta compra.
		conferir("crediarios-em-papel.xlsx", modelo)
				.andExpect(jsonPath("$.erros[0].mensagem").value("A planilha não tem nenhuma compra preenchida embaixo dos títulos."));
	}

	@Test
	void arquivoDoExcelAntigoTemMensagemPropria() throws Exception {
		byte[] xls = { (byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0, (byte) 0xA1, (byte) 0xB1, 0x1A, (byte) 0xE1, 0 };
		conferir("velho.xls", xls).andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem", containsString(".xlsx")));
	}

}
