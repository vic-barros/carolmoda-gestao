package br.com.carolmoda.crediario.dto;

import java.math.BigDecimal;

/**
 * Linha da lista de clientes: o cadastro e a situação dela no crediário.
 *
 * @param familia      nome da ficha de família; {@code null} quando não faz parte de nenhuma
 * @param saldoDevedor quanto ela deve em todas as compras abertas
 * @param totalVencido parte do saldo que já venceu
 */
public record ClienteNaLista(ClienteResumo cliente, String familia, BigDecimal saldoDevedor, BigDecimal totalVencido) {
}
