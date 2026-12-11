package br.com.carolmoda.caixa.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import br.com.carolmoda.caixa.model.TipoDeMovimento;

public record MovimentoDeCaixaResumo(Long id, TipoDeMovimento tipo, BigDecimal valor, String motivo,
		LocalDateTime registradoEm, Long registradoPor) {
}
