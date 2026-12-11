package br.com.carolmoda.caixa;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record MovimentoDeCaixaResumo(Long id, TipoDeMovimento tipo, BigDecimal valor, String motivo,
		LocalDateTime registradoEm, Long registradoPor) {
}
