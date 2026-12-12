package br.com.carolmoda.crediario.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * @param situacao ABERTA, QUITADA (todas as parcelas pagas) ou CANCELADA (junto com a venda)
 * @param saldo    quanto falta pagar nesta conta
 */
public record ContaResumo(Long id, Long vendaId, Long clienteId, LocalDateTime criadaEm, BigDecimal valorTotal,
		int intervaloDias, String situacao, BigDecimal saldo, List<ParcelaResumo> parcelas) {
}
