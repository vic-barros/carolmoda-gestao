package br.com.carolmoda.infra.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import br.com.carolmoda.shared.util.Datas;

/**
 * O único relógio do sistema, no fuso da loja. Services e controllers recebem o {@link Clock} e passam a hora para as
 * entidades ({@code agora}); ninguém lê a hora sem ele (o {@code RelogioUnicoTests} confere).
 * <p>
 * Nos testes, o {@code RelogioDeTeste} toma o lugar deste e pode avançar dias, para testar vencimento, atraso e prazo
 * de troca sem esperar o calendário.
 */
@Configuration
class ConfiguracaoDoRelogio {

	@Bean
	Clock relogio() {
		return Clock.system(Datas.FUSO_DA_LOJA);
	}

}
