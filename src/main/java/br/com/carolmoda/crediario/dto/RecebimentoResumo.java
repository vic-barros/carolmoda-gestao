package br.com.carolmoda.crediario.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import br.com.carolmoda.caixa.dto.FormaDePagamento;

/**
 * @param abatimentos     quanto foi para cada parcela, da mais antiga para a mais nova (RN06)
 * @param saldoDevedor    quanto a cliente ainda deve depois deste recebimento (só na resposta do recebimento)
 */
public record RecebimentoResumo(Long id, Long clienteId, LocalDateTime recebidoEm, Long recebidoPor,
		BigDecimal valor, FormaDePagamento forma, BigDecimal dinheiroRecebido, BigDecimal troco, String observacao,
		List<AbatimentoResumo> abatimentos, BigDecimal saldoDevedor) {
}
