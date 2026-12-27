package br.com.carolmoda;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Ninguém lê a hora fora do relógio único ({@code ConfiguracaoDoRelogio}). Uma chamada solta a
 * {@code LocalDate.now()} usaria o fuso da máquina e não andaria com o relógio dos testes, e os testes de vencimento,
 * atraso e prazo de troca deixariam de provar alguma coisa.
 */
class RelogioUnicoTests {

	private static final Pattern HORA_SOLTA = Pattern.compile(
			"\\b(LocalDate|LocalDateTime|LocalTime|Instant|ZonedDateTime|OffsetDateTime|YearMonth|Year)\\.now\\(\\s*\\)"
					+ "|System\\.currentTimeMillis\\(\\)|new Date\\(\\)");

	@Test
	void codigoDoSistemaSoLeAHoraPeloRelogio() throws IOException {
		List<String> soltas = new ArrayList<>();
		try (Stream<Path> arquivos = Files.walk(Path.of("src/main/java"))) {
			for (Path arquivo : arquivos.filter(p -> p.toString().endsWith(".java")).toList()) {
				List<String> linhas = Files.readAllLines(arquivo);
				for (int i = 0; i < linhas.size(); i++) {
					if (HORA_SOLTA.matcher(linhas.get(i)).find()) {
						soltas.add(arquivo + ":" + (i + 1) + "  " + linhas.get(i).strip());
					}
				}
			}
		}
		assertThat(soltas).as("Use LocalDate.now(relogio) com o Clock injetado").isEmpty();
	}

}
