package br.com.carolmoda.crediario.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Ficha de família: as pessoas e o total que a família deve somando todas elas.
 */
public record FamiliaResumo(Long id, String nome, LocalDateTime criadaEm, BigDecimal saldoDevedor,
		BigDecimal totalVencido, List<MembroDaFamilia> membros) {
}
