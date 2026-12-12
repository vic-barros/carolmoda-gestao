package br.com.carolmoda.crediario.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import br.com.carolmoda.caixa.dto.FormaDePagamento;

/**
 * @param abatimentos     quanto foi para cada parcela, da mais antiga para a mais nova (RN06)
 * @param estornadoEm     quando o recebimento foi estornado; {@code null} se vale. Estornado, ele não abate nada
 * @param saldoDevedor    quanto a cliente deve depois deste recebimento ou estorno (só na resposta dessas operações)
 */
public record RecebimentoResumo(Long id, Long clienteId, LocalDateTime recebidoEm, Long recebidoPor,
		BigDecimal valor, FormaDePagamento forma, BigDecimal dinheiroRecebido, BigDecimal troco, String observacao,
		List<AbatimentoResumo> abatimentos, LocalDateTime estornadoEm, Long estornadoPor, String motivoEstorno,
		BigDecimal saldoDevedor) {
}
