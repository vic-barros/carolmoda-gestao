package br.com.carolmoda.crediario.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * @param vendaId       {@code null} quando a conta veio de uma ficha em papel
 * @param origem        VENDA (lançada no sistema) ou PAPEL (importada das fichas, RF37)
 * @param dataDaCompra  dia da compra; nas contas do papel, o que estava na ficha
 * @param descricao     o que comprou, só nas contas do papel (nas de venda fica na venda)
 * @param situacao      ABERTA, QUITADA (todas as parcelas pagas) ou CANCELADA (junto com a venda)
 * @param saldo         quanto falta pagar nesta conta
 * @param intervaloDias {@code null} quando as parcelas são mensais (mesmo dia dos meses seguintes)
 */
public record ContaResumo(Long id, Long vendaId, Long clienteId, LocalDateTime criadaEm, String origem,
		LocalDate dataDaCompra, String descricao, BigDecimal valorTotal, Integer intervaloDias, String situacao,
		BigDecimal saldo, List<ParcelaResumo> parcelas) {
}
