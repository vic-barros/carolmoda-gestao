package br.com.carolmoda.vendas.dto;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Venda sem itens (fase 1).
 *
 * @param descricao        opcional, ex.: "2 blusas e 1 sandália"
 * @param dinheiroRecebido quanto a cliente entregou em dinheiro, para calcular o troco; vazio quando deu o valor exato
 */
public record NovaVenda(
		@NotNull(message = "Informe o valor da venda.")
		@Positive(message = "O valor da venda precisa ser maior que zero.")
		@Digits(integer = 10, fraction = 2, message = "Use no máximo 2 casas decimais.") BigDecimal valorTotal,
		@Size(max = 200, message = "Use no máximo 200 caracteres.") String descricao,
		@NotEmpty(message = "Informe pelo menos uma forma de pagamento.") List<@Valid @NotNull NovoPagamento> pagamentos,
		@PositiveOrZero(message = "O valor não pode ser negativo.")
		@Digits(integer = 10, fraction = 2, message = "Use no máximo 2 casas decimais.") BigDecimal dinheiroRecebido) {
}
