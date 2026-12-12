package br.com.carolmoda.vendas.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import br.com.carolmoda.caixa.dto.FormaDePagamento;

/**
 * @param parcelasNoCartao só no crédito: em quantas vezes foi passado na maquineta (opcional)
 */
public record NovoPagamento(
		@NotNull(message = "Informe a forma de pagamento.") FormaDePagamento forma,
		@NotNull(message = "Informe o valor.")
		@Positive(message = "O valor precisa ser maior que zero.")
		@Digits(integer = 10, fraction = 2, message = "Use no máximo 2 casas decimais.") BigDecimal valor,
		Integer parcelasNoCartao) {
}
