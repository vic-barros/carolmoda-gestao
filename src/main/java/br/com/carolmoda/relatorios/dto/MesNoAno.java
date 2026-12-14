package br.com.carolmoda.relatorios.dto;

import java.math.BigDecimal;

/**
 * @param parcial o mês atual, ainda em andamento
 * @param futuro  mês que ainda não começou (total zero)
 */
public record MesNoAno(int mes, BigDecimal total, long quantidade, boolean parcial, boolean futuro) {
}
