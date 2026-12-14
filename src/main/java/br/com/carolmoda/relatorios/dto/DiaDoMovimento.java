package br.com.carolmoda.relatorios.dto;

import java.time.LocalDate;
import java.util.List;

/** Um dia do movimento: o quadro de totais e a lista de lançamentos, na ordem em que aconteceram. */
public record DiaDoMovimento(LocalDate data, MovimentoFinanceiro resumo, List<LancamentoDoMovimento> lancamentos) {
}
