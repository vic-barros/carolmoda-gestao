package br.com.carolmoda.vendas.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Vendas de um dia, da mais recente para a mais antiga.
 *
 * @param quantidade   número de vendas concluídas (canceladas não contam)
 * @param totalVendido soma das vendas concluídas
 * @param vendas       todas as vendas do dia, inclusive as canceladas
 */
public record VendasDoDia(LocalDate data, int quantidade, BigDecimal totalVendido, List<VendaResumo> vendas) {
}
