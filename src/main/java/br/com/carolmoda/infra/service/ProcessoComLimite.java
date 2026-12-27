package br.com.carolmoda.infra.service;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Roda um programa externo (o pg_dump) com tempo máximo de verdade.
 * <p>
 * A saída vai para um arquivo temporário. Ler a saída direto do processo prende quem lê até o programa terminar, e aí
 * o tempo máximo nunca chegaria a valer: um pg_dump travado prenderia o backup para sempre.
 */
final class ProcessoComLimite {

	/** O programa não pôde nem ser iniciado (caminho errado, por exemplo). */
	static final class ProgramaNaoIniciou extends IOException {

		ProgramaNaoIniciou(String programa, IOException causa) {
			super("Não consegui iniciar " + programa, causa);
		}

	}

	/** O programa passou do tempo máximo e foi encerrado. */
	static final class TempoEsgotado extends IOException {

		TempoEsgotado(Duration limite) {
			super("passou de " + (limite.toMinutes() > 0 ? limite.toMinutes() + " minutos" : limite.toSeconds() + " segundos")
					+ " e foi interrompido");
		}

	}

	record Resultado(int codigoDeSaida, String saida) {
	}

	private ProcessoComLimite() {
	}

	static Resultado executar(List<String> comando, Map<String, String> ambiente, Duration limite)
			throws IOException, InterruptedException {
		Path saida = Files.createTempFile("carolmoda-processo", ".log");
		try {
			ProcessBuilder construtor = new ProcessBuilder(comando);
			construtor.environment().putAll(ambiente);
			construtor.redirectErrorStream(true);
			construtor.redirectOutput(saida.toFile());
			Process processo;
			try {
				processo = construtor.start();
			}
			catch (IOException e) {
				throw new ProgramaNaoIniciou(comando.getFirst(), e);
			}
			if (!processo.waitFor(limite.toMillis(), TimeUnit.MILLISECONDS)) {
				processo.descendants().forEach(ProcessHandle::destroyForcibly);
				processo.destroyForcibly();
				processo.waitFor(10, TimeUnit.SECONDS);
				throw new TempoEsgotado(limite);
			}
			return new Resultado(processo.exitValue(), Files.readString(saida, Charset.defaultCharset()).strip());
		}
		finally {
			try {
				Files.deleteIfExists(saida);
			}
			catch (IOException e) {
				// arquivo temporário; o sistema operacional limpa depois
			}
		}
	}

}
