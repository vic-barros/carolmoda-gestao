package br.com.carolmoda.carolmoda_gestao;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class CarolmodaGestaoApplicationTests {

	@Test
	void contextLoads() {
	}

}
