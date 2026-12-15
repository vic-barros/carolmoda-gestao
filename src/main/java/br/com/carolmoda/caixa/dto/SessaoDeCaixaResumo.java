package br.com.carolmoda.caixa.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Situação de uma sessão de caixa. Com o caixa aberto, é a prévia do fechamento; depois de fechado,
 * traz também o conferido e a diferença de cada destino.
 *
 * @param totalVendas              soma das vendas concluídas na sessão, em todas as formas (inclusive crediário)
 * @param totalVendasNoCrediario   parte das vendas que ficou a prazo; não entra em nenhum destino
 * @param totalRecebidoCrediario   pagamentos de parcelas do crediário recebidos na sessão
 * @param totalDevolvidoEmDinheiro devoluções de venda pagas em dinheiro na sessão (saíram da gaveta)
 * @param dinheiroEsperadoNaGaveta troco inicial + vendas em dinheiro + suprimentos − sangrias − devoluções em dinheiro
 * @param totaisPorForma           total de cada forma de pagamento, somando vendas e recebimentos (todas as formas,
 *                                 mesmo zeradas)
 * @param destinos                 esperado, conferido e diferença de cada destino do dinheiro
 */
public record SessaoDeCaixaResumo(Long id, String situacao, BigDecimal trocoInicial, LocalDateTime abertaEm,
		Long abertaPor, LocalDateTime fechadaEm, Long fechadaPor, BigDecimal totalVendas,
		BigDecimal totalVendasNoCrediario, BigDecimal totalRecebidoCrediario, BigDecimal totalDevolvidoEmDinheiro,
		BigDecimal totalSuprimentos, BigDecimal totalSangrias, BigDecimal dinheiroEsperadoNaGaveta,
		List<TotalPorForma> totaisPorForma, List<ConferenciaPorDestino> destinos, String observacaoFechamento,
		List<MovimentoDeCaixaResumo> movimentos) {
}
