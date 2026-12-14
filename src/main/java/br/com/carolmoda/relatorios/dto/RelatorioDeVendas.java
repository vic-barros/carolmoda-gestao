package br.com.carolmoda.relatorios.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import br.com.carolmoda.vendas.dto.ResumoDeVendas;
import br.com.carolmoda.vendas.dto.TotalDoDia;
import br.com.carolmoda.vendas.dto.TotalPorFormaDeVenda;

/** Vendas por período, forma de pagamento e vendedora (RF31). */
public record RelatorioDeVendas(LocalDate de, LocalDate ate, ResumoDeVendas resumo, BigDecimal ticketMedio,
		List<TotalPorFormaDeVenda> porForma, List<VendasDaUsuaria> porUsuaria, List<TotalDoDia> porDia) {
}
