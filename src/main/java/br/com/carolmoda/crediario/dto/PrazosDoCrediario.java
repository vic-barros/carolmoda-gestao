package br.com.carolmoda.crediario.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Como a parte a prazo de uma venda vai ser paga (RF18, RF38).
 *
 * @param parcelas           de 1 a 4
 * @param primeiroVencimento opcional; sem ele, vence um mês depois de hoje (mesmo dia do mês seguinte)
 * @param intervaloDias      opcional; sem ele, as parcelas são mensais, no mesmo dia dos meses seguintes
 */
public record PrazosDoCrediario(
		@NotNull(message = "Informe em quantas parcelas.")
		@Min(value = 1, message = "O crediário pode ser de 1 a 4 parcelas.")
		@Max(value = 4, message = "O crediário pode ser de 1 a 4 parcelas.") Integer parcelas,
		LocalDate primeiroVencimento,
		@Min(value = 1, message = "O intervalo precisa ser de 1 a 90 dias.")
		@Max(value = 90, message = "O intervalo precisa ser de 1 a 90 dias.") Integer intervaloDias) {
}
