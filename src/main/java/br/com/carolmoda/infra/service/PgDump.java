package br.com.carolmoda.infra.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import br.com.carolmoda.infra.config.PropriedadesDeBackup;
import lombok.RequiredArgsConstructor;

/**
 * Backup pelo pg_dump do PostgreSQL, no formato "custom" (comprimido, restaurado com pg_restore).
 * A senha vai pela variável PGPASSWORD do processo, nunca na linha de comando.
 */
@Component
@RequiredArgsConstructor
public class PgDump implements GeradorDeDump {

	private static final Pattern URL = Pattern.compile("jdbc:postgresql://([^:/]+)(?::(\\d+))?/([^?]+).*");
	private static final long TEMPO_MAXIMO_MINUTOS = 10;

	private final PropriedadesDeBackup propriedades;

	@Value("${spring.datasource.url}")
	private final String url;

	@Value("${spring.datasource.username}")
	private final String usuario;

	@Value("${spring.datasource.password}")
	private final String senha;

	@Override
	public void gerar(Path destino) throws IOException, InterruptedException {
		Matcher m = URL.matcher(url);
		if (!m.matches()) {
			throw new IllegalStateException("Não entendi o endereço do banco: " + url);
		}
		ProcessBuilder processo = new ProcessBuilder(propriedades.pgDump(), "--format=custom", "--no-owner",
				"--host", m.group(1), "--port", m.group(2) != null ? m.group(2) : "5432", "--username", usuario,
				"--file", destino.toString(), m.group(3));
		processo.environment().put("PGPASSWORD", senha);
		processo.redirectErrorStream(true);

		Process execucao;
		try {
			execucao = processo.start();
		}
		catch (IOException e) {
			throw new IOException("Não encontrei o pg_dump em \"" + propriedades.pgDump()
					+ "\". Confira PG_DUMP nas configurações do backup.", e);
		}
		byte[] saida = execucao.getInputStream().readAllBytes();
		if (!execucao.waitFor(TEMPO_MAXIMO_MINUTOS, TimeUnit.MINUTES)) {
			execucao.destroyForcibly();
			throw new IOException("O pg_dump passou de " + TEMPO_MAXIMO_MINUTOS + " minutos e foi interrompido.");
		}
		if (execucao.exitValue() != 0) {
			throw new IOException("O pg_dump terminou com erro: " + new String(saida, StandardCharsets.UTF_8).strip());
		}
	}

}
