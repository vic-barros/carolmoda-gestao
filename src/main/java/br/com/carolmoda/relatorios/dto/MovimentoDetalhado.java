package br.com.carolmoda.relatorios.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Movimento do período separado por dia, com o total do período (exportação em PDF e Excel).
 *
 * @param dias    só os dias que tiveram algum lançamento
 * @param periodo o quadro de totais somando todos os dias
 */
public record MovimentoDetalhado(LocalDate de, LocalDate ate, List<DiaDoMovimento> dias, MovimentoFinanceiro periodo) {
}
