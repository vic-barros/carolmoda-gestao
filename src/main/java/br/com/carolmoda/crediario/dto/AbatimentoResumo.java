package br.com.carolmoda.crediario.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record AbatimentoResumo(Long parcelaId, Long contaId, int numeroDaParcela, LocalDate vencimento,
		BigDecimal valor) {
}
