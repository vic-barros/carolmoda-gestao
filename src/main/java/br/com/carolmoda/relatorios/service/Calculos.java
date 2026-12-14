package br.com.carolmoda.relatorios.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Contas comuns do dashboard e dos relatórios. */
final class Calculos {

	private static final BigDecimal CEM = BigDecimal.valueOf(100);

	private Calculos() {
	}

	/** total ÷ quantidade, com 2 casas; {@code null} sem quantidade. */
	static BigDecimal media(BigDecimal total, long quantidade) {
		return quantidade == 0 ? null : total.divide(BigDecimal.valueOf(quantidade), 2, RoundingMode.HALF_EVEN);
	}

	/** (atual − anterior) ÷ anterior × 100, com 1 casa; {@code null} quando o anterior é zero. */
	static BigDecimal variacao(BigDecimal atual, BigDecimal anterior) {
		if (anterior == null || anterior.signum() == 0) {
			return null;
		}
		return atual.subtract(anterior).multiply(CEM).divide(anterior, 1, RoundingMode.HALF_EVEN);
	}

}
