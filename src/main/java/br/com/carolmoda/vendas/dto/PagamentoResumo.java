package br.com.carolmoda.vendas.dto;

import java.math.BigDecimal;

import br.com.carolmoda.caixa.dto.DestinoDoDinheiro;
import br.com.carolmoda.caixa.dto.FormaDePagamento;

public record PagamentoResumo(FormaDePagamento forma, DestinoDoDinheiro destino, BigDecimal valor,
		Integer parcelasNoCartao) {
}
