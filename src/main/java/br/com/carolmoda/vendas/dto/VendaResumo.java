package br.com.carolmoda.vendas.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record VendaResumo(Long id, Long sessaoCaixaId, LocalDateTime registradaEm, Long registradaPor,
		BigDecimal valorTotal, String descricao, List<PagamentoResumo> pagamentos, BigDecimal dinheiroRecebido,
		BigDecimal troco, String situacao, LocalDateTime canceladaEm, Long canceladaPor, String motivoCancelamento) {
}
