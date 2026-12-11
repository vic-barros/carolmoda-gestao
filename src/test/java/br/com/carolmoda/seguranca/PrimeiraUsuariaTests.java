package br.com.carolmoda.seguranca;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;

/**
 * Mesmo com as variáveis PRIMEIRA_USUARIA_* definidas na máquina, os testes não podem
 * criar a primeira usuária: ela ficaria gravada no banco de testes e conflitaria
 * com as usuárias que os próprios testes cadastram.
 */
@SpringBootTest(properties = {
		"PRIMEIRA_USUARIA_LOGIN=carol",
		"PRIMEIRA_USUARIA_SENHA=senha123" })
@ActiveProfiles("test")
class PrimeiraUsuariaTests {

	@Autowired
	ApplicationContext contexto;

	@Test
	void naoRodaNoPerfilDeTeste() {
		assertThat(contexto.containsBean("primeiraUsuaria")).isFalse();
	}

}
