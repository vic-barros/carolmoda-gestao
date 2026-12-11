package br.com.carolmoda;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Sobe a aplicação inteira contra o banco de testes local (carolmoda_teste),
 * rodando as migrações do Flyway. Não usa Docker.
 */
@SpringBootTest
@ActiveProfiles("test")
class CarolmodaGestaoApplicationTests {

	@Test
	void contextLoads() {
	}

}
