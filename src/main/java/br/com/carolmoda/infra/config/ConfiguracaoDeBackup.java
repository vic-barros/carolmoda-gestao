package br.com.carolmoda.infra.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/** Liga as propriedades do backup e a execução em segundo plano (o backup não trava o fechamento do caixa). */
@Configuration
@EnableAsync
@EnableConfigurationProperties(PropriedadesDeBackup.class)
class ConfiguracaoDeBackup {
}
