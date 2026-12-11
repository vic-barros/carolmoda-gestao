package br.com.carolmoda;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

/**
 * Garante que um módulo só use o que outro expõe no seu pacote principal,
 * sem acessar classes internas (subpacotes) de outro módulo.
 */
class ModularidadeTests {

	@Test
	void verificaFronteirasEntreModulos() {
		ApplicationModules.of(CarolmodaGestaoApplication.class).verify();
	}

}
