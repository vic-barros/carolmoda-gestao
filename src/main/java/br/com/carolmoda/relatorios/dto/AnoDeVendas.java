package br.com.carolmoda.relatorios.dto;

import java.math.BigDecimal;
import java.util.List;

/** Evolução das vendas mês a mês no ano (RF62). Sempre os 12 meses. */
public record AnoDeVendas(int ano, BigDecimal total, long quantidade, List<MesNoAno> meses) {
}
