package br.com.carolmoda.vendas.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import br.com.carolmoda.crediario.dto.ContaResumo;

/**
 * @param crediario  a conta do crediário gerada pela venda, com as parcelas; {@code null} quando não houve crediário
 * @param devolvido  soma das devoluções desta venda
 * @param devolucoes devoluções desta venda, da mais antiga para a mais nova
 */
public record VendaResumo(Long id, Long sessaoCaixaId, LocalDateTime registradaEm, Long registradaPor,
		BigDecimal valorTotal, String descricao, Long clienteId, List<PagamentoResumo> pagamentos,
		BigDecimal dinheiroRecebido, BigDecimal troco, String situacao, LocalDateTime canceladaEm, Long canceladaPor,
		String motivoCancelamento, ContaResumo crediario, BigDecimal devolvido, List<DevolucaoResumo> devolucoes) {
}
