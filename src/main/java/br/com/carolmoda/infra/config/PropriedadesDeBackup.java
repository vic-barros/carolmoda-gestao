package br.com.carolmoda.infra.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuração do backup, de {@code carolmoda.backup.*} no application.yml (ou do .env).
 *
 * @param pasta      pasta do backup neste computador
 * @param pastaNuvem pasta sincronizada pelo Google Drive para computador; vazia = sem cópia na nuvem
 * @param pastaHd    pasta no HD externo; vazia = sem cópia no HD
 * @param pgDump     caminho do executável pg_dump
 * @param manter     quantos backups guardar em cada pasta
 * @param aoIniciar  faz backup ao iniciar o sistema, se o último com sucesso tiver mais de um dia
 * @param aoFecharOCaixa faz backup depois de cada fechamento do caixa (desligado só nos testes)
 */
@ConfigurationProperties("carolmoda.backup")
public record PropriedadesDeBackup(String pasta, String pastaNuvem, String pastaHd, String pgDump, int manter,
		boolean aoIniciar, boolean aoFecharOCaixa) {
}
