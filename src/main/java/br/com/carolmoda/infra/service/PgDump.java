package br.com.carolmoda.infra.service;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import br.com.carolmoda.infra.config.PropriedadesDeBackup;
import lombok.RequiredArgsConstructor;

/**
 * Backup pelo pg_dump do PostgreSQL, no formato "custom" (comprimido, restaurado com pg_restore).
 * A senha vai pela variável PGPASSWORD do processo, nunca na linha de comando; com {@code --no-password} o pg_dump
 * nunca fica esperando alguém digitar a senha.
 */
@Component
@RequiredArgsConstructor
public class PgDump implements GeradorDeDump {

	private static final Pattern URL = Pattern.compile("jdbc:postgresql://([^:/]+)(?::(\\d+))?/([^?]+).*");
	private static final Duration TEMPO_MAXIMO = Duration.ofMinutes(10);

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
		List<String> comando = List.of(propriedades.pgDump(), "--format=custom", "--no-owner", "--no-password",
				"--host", m.group(1), "--port", m.group(2) != null ? m.group(2) : "5432", "--username", usuario,
				"--file", destino.toString(), m.group(3));
		ProcessoComLimite.Resultado resultado;
		try {
			resultado = ProcessoComLimite.executar(comando, senha == null ? Map.of() : Map.of("PGPASSWORD", senha),
					TEMPO_MAXIMO);
		}
		catch (ProcessoComLimite.ProgramaNaoIniciou e) {
			throw new IOException("Não encontrei o pg_dump em \"" + propriedades.pgDump()
					+ "\". Confira PG_DUMP nas configurações do backup.", e);
		}
		catch (ProcessoComLimite.TempoEsgotado e) {
			throw new IOException("O pg_dump " + e.getMessage() + ".", e);
		}
		if (resultado.codigoDeSaida() != 0) {
			throw new IOException("O pg_dump terminou com erro: " + resultado.saida());
		}
	}

}
