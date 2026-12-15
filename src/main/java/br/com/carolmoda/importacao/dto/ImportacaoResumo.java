package br.com.carolmoda.importacao.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Uma planilha importada. */
public record ImportacaoResumo(Long id, String arquivo, int linhas, int clientesNovas, int clientesExistentes,
		int familiasNovas, int compras, BigDecimal valorTotal, LocalDateTime importadaEm, Long importadaPor) {
}
