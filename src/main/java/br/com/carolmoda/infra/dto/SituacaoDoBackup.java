package br.com.carolmoda.infra.dto;

import java.util.List;

/**
 * Quadro "Backup" das Configurações.
 *
 * @param emDia              houve backup com sucesso nos últimos 2 dias
 * @param ultimoComSucesso   {@code null} se nunca houve
 * @param pastaNuvem         {@code null} se não configurada
 * @param pastaHd            {@code null} se não configurada
 * @param recentes           os 10 últimos, do mais novo para o mais antigo
 */
public record SituacaoDoBackup(boolean emDia, BackupResumo ultimoComSucesso, String pasta, String pastaNuvem,
		boolean nuvemDisponivel, String pastaHd, boolean hdDisponivel, List<BackupResumo> recentes) {
}
