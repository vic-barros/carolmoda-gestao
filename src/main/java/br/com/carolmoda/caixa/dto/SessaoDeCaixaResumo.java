package br.com.carolmoda.caixa.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Situação do caixa aberto.
 *
 * @param dinheiroEsperadoNaGaveta troco inicial + suprimentos − sangrias. Quando o lançamento de
 *                                 vendas existir, passa a somar também os recebimentos em dinheiro.
 */
public record SessaoDeCaixaResumo(Long id, String situacao, BigDecimal trocoInicial, LocalDateTime abertaEm,
		Long abertaPor, BigDecimal totalSuprimentos, BigDecimal totalSangrias, BigDecimal dinheiroEsperadoNaGaveta,
		List<MovimentoDeCaixaResumo> movimentos) {
}
