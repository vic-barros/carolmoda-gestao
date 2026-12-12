package br.com.carolmoda.caixa.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Valores conferidos no fechamento, um por destino (RF29).
 *
 * @param dinheiroNaGaveta dinheiro contado na gaveta, incluindo o troco que fica para o dia seguinte
 * @param maquineta        total do relatório da maquineta (débito, crédito e Pix)
 * @param contaCnpj        total de Pix no extrato da conta do CNPJ
 * @param observacao       obrigatória quando algum destino não bate com o esperado
 */
public record FechamentoDeCaixa(
		@NotNull(message = "Informe o dinheiro contado na gaveta.")
		@PositiveOrZero(message = "O valor não pode ser negativo.")
		@Digits(integer = 10, fraction = 2, message = "Use no máximo 2 casas decimais.") BigDecimal dinheiroNaGaveta,
		@NotNull(message = "Informe o total do relatório da maquineta.")
		@PositiveOrZero(message = "O valor não pode ser negativo.")
		@Digits(integer = 10, fraction = 2, message = "Use no máximo 2 casas decimais.") BigDecimal maquineta,
		@NotNull(message = "Informe o total de Pix no extrato do CNPJ.")
		@PositiveOrZero(message = "O valor não pode ser negativo.")
		@Digits(integer = 10, fraction = 2, message = "Use no máximo 2 casas decimais.") BigDecimal contaCnpj,
		@Size(max = 500, message = "Use no máximo 500 caracteres.") String observacao) {
}
