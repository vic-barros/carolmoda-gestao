package br.com.carolmoda.infra;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import br.com.carolmoda.TesteDeApi;
import br.com.carolmoda.caixa.dto.CaixaFechado;
import br.com.carolmoda.infra.dto.BackupResumo;
import br.com.carolmoda.infra.dto.MotivoDoBackup;
import br.com.carolmoda.infra.service.BackupService;
import br.com.carolmoda.infra.service.GeradorDeDump;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@RecordApplicationEvents
class BackupTests extends TesteDeApi {

	static final Path RAIZ;
	static final Path LOCAL;
	static final Path NUVEM;
	static final AtomicBoolean FALHAR = new AtomicBoolean(false);
	static final AtomicBoolean HAVIA_TRANSACAO = new AtomicBoolean(false);

	static {
		try {
			RAIZ = Files.createTempDirectory("carolmoda-backup-teste");
			LOCAL = RAIZ.resolve("local");
			NUVEM = RAIZ.resolve("nuvem");
			// Um arquivo comum no lugar da pasta: criar a pasta do HD falha, como com o HD desligado.
			Files.writeString(RAIZ.resolve("hd-desligado"), "");
		}
		catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	@DynamicPropertySource
	static void pastas(DynamicPropertyRegistry registro) {
		registro.add("carolmoda.backup.pasta", LOCAL::toString);
		registro.add("carolmoda.backup.pasta-nuvem", NUVEM::toString);
		registro.add("carolmoda.backup.pasta-hd", () -> RAIZ.resolve("hd-desligado").resolve("backups").toString());
		registro.add("carolmoda.backup.manter", () -> "3");
	}

	@TestConfiguration
	static class GeradorFalso {

		@Bean
		@Primary
		GeradorDeDump geradorFalso() {
			return destino -> {
				HAVIA_TRANSACAO.set(TransactionSynchronizationManager.isActualTransactionActive());
				if (FALHAR.get()) {
					Files.writeString(destino, "pela metade");
					throw new IOException("O pg_dump terminou com erro: conexão recusada");
				}
				Files.writeString(destino, "PGDMP falso");
			};
		}

	}

	@Autowired
	BackupService backup;

	@Autowired
	ApplicationEvents eventos;

	@Autowired
	JdbcTemplate jdbc;

	@BeforeEach
	void limpar() throws IOException {
		FALHAR.set(false);
		HAVIA_TRANSACAO.set(true);
		for (Path pasta : List.of(LOCAL, NUVEM)) {
			if (Files.isDirectory(pasta)) {
				try (Stream<Path> arquivos = Files.list(pasta)) {
					for (Path a : arquivos.toList()) {
						Files.delete(a);
					}
				}
			}
		}
	}

	List<String> arquivos(Path pasta) throws IOException {
		try (Stream<Path> lista = Files.list(pasta)) {
			return lista.map(p -> p.getFileName().toString()).sorted().toList();
		}
	}

	@Test
	void backupManualGravaAquiENaNuvem() throws Exception {
		mvc.perform(post("/api/backups").session(sessao).with(csrf()))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.situacao").value("SUCESSO"))
				.andExpect(jsonPath("$.motivo").value("MANUAL"))
				.andExpect(jsonPath("$.copiaNuvem").value("OK"))
				.andExpect(jsonPath("$.copiaHd").value("PASTA_INDISPONIVEL"))
				.andExpect(jsonPath("$.tamanhoBytes").value(11))
				.andExpect(jsonPath("$.solicitadoPor").value(idUsuaria));

		List<String> locais = arquivos(LOCAL);
		assertThat(locais).hasSize(1);
		assertThat(locais.getFirst()).startsWith("carolmoda-").endsWith(".dump");
		assertThat(arquivos(NUVEM)).isEqualTo(locais);
	}

	@Test
	void guardaSoOsMaisNovosEmCadaPasta() throws Exception {
		Files.createDirectories(LOCAL);
		Files.createDirectories(NUVEM);
		for (String velho : List.of("carolmoda-2026-01-01_180000.dump", "carolmoda-2026-01-02_180000.dump",
				"carolmoda-2026-01-03_180000.dump", "carolmoda-2026-01-04_180000.dump")) {
			Files.writeString(LOCAL.resolve(velho), "velho");
			Files.writeString(NUVEM.resolve(velho), "velho");
		}
		Files.writeString(LOCAL.resolve("anotacoes.txt"), "não é backup");

		backup.fazer(MotivoDoBackup.MANUAL, idUsuaria);

		assertThat(arquivos(LOCAL)).hasSize(4)
				.contains("anotacoes.txt", "carolmoda-2026-01-04_180000.dump", "carolmoda-2026-01-03_180000.dump")
				.doesNotContain("carolmoda-2026-01-01_180000.dump", "carolmoda-2026-01-02_180000.dump");
		assertThat(arquivos(NUVEM)).hasSize(3).doesNotContain("carolmoda-2026-01-02_180000.dump");
	}

	@Test
	void falhaFicaRegistradaENaoDeixaArquivoPelaMetade() throws Exception {
		FALHAR.set(true);
		mvc.perform(post("/api/backups").session(sessao).with(csrf()))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.situacao").value("FALHA"))
				.andExpect(jsonPath("$.erro").value("O pg_dump terminou com erro: conexão recusada"))
				.andExpect(jsonPath("$.arquivo").doesNotExist());
		assertThat(arquivos(LOCAL)).isEmpty();

		mvc.perform(get("/api/backups").session(sessao))
				.andExpect(jsonPath("$.emDia").value(false))
				.andExpect(jsonPath("$.ultimoComSucesso").doesNotExist())
				.andExpect(jsonPath("$.recentes[0].situacao").value("FALHA"));
	}

	@Test
	void backupInterrompidoAntesNaoDeixaSobraNaPasta() throws Exception {
		Files.createDirectories(LOCAL);
		Files.writeString(LOCAL.resolve("carolmoda-2026-01-01_180000.dump.parcial"), "pela metade");

		backup.fazer(MotivoDoBackup.MANUAL, idUsuaria);

		assertThat(arquivos(LOCAL)).hasSize(1).allMatch(nome -> nome.endsWith(".dump"));
	}

	@Test
	void naoSeguraConexaoDoBancoEnquantoOPgDumpRoda() throws Exception {
		// Fora da thread do teste, para a transação do próprio teste não contar.
		ExecutorService outra = Executors.newSingleThreadExecutor();
		try {
			BackupResumo feito = outra.submit(() -> backup.fazer(MotivoDoBackup.MANUAL, null)).get(30, TimeUnit.SECONDS);
			assertThat(feito.situacao()).isEqualTo("SUCESSO");
			assertThat(HAVIA_TRANSACAO.get()).isFalse();
			// e a limpeza também fora, senão ela seria desfeita junto com a transação do teste
			outra.submit(() -> jdbc.update("DELETE FROM backup_realizado WHERE id = ?", feito.id())).get();
		}
		finally {
			outra.shutdownNow();
		}
	}

	@Test
	void backupDeixaDeEstarEmDiaDepoisDeDoisDias() throws Exception {
		backup.fazer(MotivoDoBackup.MANUAL, idUsuaria);
		mvc.perform(get("/api/backups").session(sessao)).andExpect(jsonPath("$.emDia").value(true));
		assertThat(backup.precisaDeBackup()).isFalse();

		relogio.avancarDias(1);
		relogio.irPara(java.time.LocalDateTime.now(relogio).plusHours(1));
		assertThat(backup.precisaDeBackup()).as("mais de 24 h: o próximo início do sistema faz outro").isTrue();
		mvc.perform(get("/api/backups").session(sessao)).andExpect(jsonPath("$.emDia").value(true));

		relogio.avancarDias(1);
		mvc.perform(get("/api/backups").session(sessao)).andExpect(jsonPath("$.emDia").value(false));
	}

	@Test
	void situacaoParaAsConfiguracoes() throws Exception {
		assertThat(backup.precisaDeBackup()).isTrue();
		backup.fazer(MotivoDoBackup.INICIALIZACAO, null);
		assertThat(backup.precisaDeBackup()).isFalse();

		mvc.perform(get("/api/backups").session(sessao))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.emDia").value(true))
				.andExpect(jsonPath("$.ultimoComSucesso.motivo").value("INICIALIZACAO"))
				.andExpect(jsonPath("$.pasta").value(LOCAL.toAbsolutePath().toString()))
				.andExpect(jsonPath("$.nuvemDisponivel").value(true))
				.andExpect(jsonPath("$.hdDisponivel").value(false))
				.andExpect(jsonPath("$.recentes.length()").value(1));
	}

	@Test
	void fecharOCaixaAvisaOBackup() throws Exception {
		mvc.perform(post("/api/caixa/abrir").session(sessao).with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"trocoInicial\": 0}")).andExpect(status().isCreated());
		mvc.perform(post("/api/caixa/fechar").session(sessao).with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"dinheiroNaGaveta\": 0, \"maquineta\": 0, \"contaCnpj\": 0}")).andExpect(status().isOk());
		assertThat(eventos.stream(CaixaFechado.class)).hasSize(1);
	}

	@Test
	void exigeLogin() throws Exception {
		mvc.perform(get("/api/backups")).andExpect(status().isUnauthorized());
	}

}
