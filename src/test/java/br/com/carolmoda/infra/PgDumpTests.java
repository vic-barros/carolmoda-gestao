package br.com.carolmoda.infra;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import br.com.carolmoda.infra.config.PropriedadesDeBackup;
import br.com.carolmoda.infra.service.PgDump;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Roda o pg_dump de verdade contra o banco de testes. Se o pg_dump não estiver configurado nesta máquina
 * (PG_DUMP), o teste é pulado, não reprovado.
 */
@SpringBootTest
@ActiveProfiles("test")
class PgDumpTests {

	@Autowired
	PgDump pgDump;

	@Autowired
	PropriedadesDeBackup propriedades;

	@Test
	void geraUmArquivoQueOPgRestoreEntende(@TempDir Path pasta) throws Exception {
		assumeTrue(pgDumpDisponivel(), "pg_dump não encontrado; configure PG_DUMP para rodar este teste");
		Path destino = pasta.resolve("teste.dump");

		pgDump.gerar(destino);

		byte[] inicio = Files.readAllBytes(destino);
		assertThat(inicio.length).isGreaterThan(1000);
		assertThat(new String(inicio, 0, 5)).isEqualTo("PGDMP");
	}

	private boolean pgDumpDisponivel() {
		try {
			return new ProcessBuilder(propriedades.pgDump(), "--version").start().waitFor() == 0;
		}
		catch (Exception e) {
			return false;
		}
	}

}
