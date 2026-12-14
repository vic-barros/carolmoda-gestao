package br.com.carolmoda.crediario.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import br.com.carolmoda.caixa.dto.FormaDePagamento;

/**
 * Pagamento de crediário. O valor pode ser parcial, de uma parcela inteira ou de várias:
 * ele abate das parcelas mais antigas primeiro (RF20, RN06).
 *
 * @param dinheiroRecebido só no dinheiro: quanto a cliente entregou, para calcular o troco
 * @param contaId          opcional: a compra que a cliente quer pagar. Com ela, o valor abate só as parcelas
 *                         dessa compra (da mais antiga para a mais nova); sem ela, vale a regra geral (RN06)
 */
public record NovoRecebimento(
		@NotNull(message = "Informe o valor.")
		@Positive(message = "O valor precisa ser maior que zero.")
		@Digits(integer = 10, fraction = 2, message = "Use no máximo 2 casas decimais.") BigDecimal valor,
		@NotNull(message = "Informe a forma de pagamento.") FormaDePagamento forma,
		@PositiveOrZero(message = "O valor não pode ser negativo.")
		@Digits(integer = 10, fraction = 2, message = "Use no máximo 2 casas decimais.") BigDecimal dinheiroRecebido,
		@Size(max = 200, message = "Use no máximo 200 caracteres.") String observacao,
		Long contaId) {
}
