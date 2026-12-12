package br.com.carolmoda.shared.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Collection;
import java.util.Locale;

/**
 * Operações com valores em reais. Todo valor de dinheiro do sistema é {@link BigDecimal} com 2 casas.
 */
public final class Dinheiro {

	public static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

	private static final Locale BRASIL = Locale.of("pt", "BR");

	private Dinheiro() {
	}

	/** Valor com exatamente 2 casas. Quem chama já validou que não há mais de 2 casas (ex.: {@code @Digits}). */
	public static BigDecimal normalizar(BigDecimal valor) {
		return valor == null ? null : valor.setScale(2, RoundingMode.UNNECESSARY);
	}

	public static BigDecimal somar(Collection<BigDecimal> valores) {
		return valores.stream().reduce(ZERO, BigDecimal::add);
	}

	/** Formato para mensagens à usuária: {@code R$ 1.234,56}. */
	public static String formatar(BigDecimal valor) {
		DecimalFormat formato = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(BRASIL));
		return (valor.signum() < 0 ? "-R$ " : "R$ ") + formato.format(valor.abs());
	}

}
