package br.com.carolmoda.vendas.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Devolução de uma venda (RF15), total ou de parte do valor.
 *
 * @param clienteId só no crédito, quando a venda foi sem cliente: quem fica com o crédito
 */
public record NovaDevolucao(
		@NotNull(message = "Informe o valor devolvido.")
		@Positive(message = "O valor precisa ser maior que zero.")
		@Digits(integer = 10, fraction = 2, message = "Use no máximo 2 casas decimais.") BigDecimal valor,
		@NotBlank(message = "Informe o motivo da devolução.")
		@Size(max = 200, message = "Use no máximo 200 caracteres.") String motivo,
		@NotNull(message = "Escolha se devolve em dinheiro ou em crédito.") DestinoDaDevolucao destino,
		Long clienteId) {
}
