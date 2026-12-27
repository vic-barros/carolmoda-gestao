package br.com.carolmoda.infra.service;

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * O backup roda o pg_dump com tempo máximo. Se o pg_dump travar, o tempo máximo precisa valer de verdade: senão o
 * backup fica preso para sempre e todos os seguintes são pulados como "já em andamento".
 */
class ProcessoComLimiteTests {

	@Test
	void programaTravadoEInterrompidoNoTempoMaximo() {
		long inicio = System.nanoTime();
		assertThatThrownBy(() -> ProcessoComLimite.executar(java("dorme", "60"), Map.of(), Duration.ofSeconds(2)))
				.isInstanceOf(ProcessoComLimite.TempoEsgotado.class)
				.hasMessage("passou de 2 segundos e foi interrompido");
		assertThat(Duration.ofNanos(System.nanoTime() - inicio)).isLessThan(Duration.ofSeconds(30));
	}

	@Test
	void devolveACodigoDeSaidaEOQueOProgramaEscreveu() throws Exception {
		ProcessoComLimite.Resultado r = ProcessoComLimite.executar(java("fala", "deu-errado", "3"), Map.of(),
				Duration.ofSeconds(60));
		assertThat(r.codigoDeSaida()).isEqualTo(3);
		// "contém": em alguns computadores o Java escreve avisos do ambiente antes
		assertThat(r.saida()).contains("deu-errado");
	}

	@Test
	void programaQueNaoExisteAvisaQueNaoIniciou() {
		assertThatThrownBy(() -> ProcessoComLimite.executar(List.of("programa-que-nao-existe-carolmoda"), Map.of(),
				Duration.ofSeconds(5)))
				.isInstanceOf(ProcessoComLimite.ProgramaNaoIniciou.class);
	}

	/** Roda o {@link ProgramaDeTeste} com o próprio Java dos testes (funciona no Windows e no Linux). */
	private static List<String> java(String... argumentos) {
		List<String> comando = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
				"-cp", System.getProperty("java.class.path"), ProgramaDeTeste.class.getName()));
		comando.addAll(List.of(argumentos));
		return comando;
	}

}
