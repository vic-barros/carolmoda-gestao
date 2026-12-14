package br.com.carolmoda.crediario.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import br.com.carolmoda.caixa.dto.FormaDePagamento;
import br.com.carolmoda.infra.dto.DadosDaLoja;

/**
 * Recibo de um pagamento de crediário (RF23), para imprimir na térmica de 80 mm ou mandar pelo WhatsApp.
 *
 * @param numero               número do recibo (o id do recebimento)
 * @param saldoDevedor         quanto a cliente deve na data de emissão do recibo ({@code emitidoEm})
 * @param proximoVencimento    a parcela em aberto mais antiga; {@code null} quando não deve mais nada
 * @param estornado            o pagamento foi estornado depois: o recibo sai marcado como estornado
 * @param linkWhatsApp         {@code null} se a cliente não tem telefone
 */
public record ReciboDePagamento(DadosDaLoja loja, Long numero, LocalDateTime data, String recebidoPor, Long clienteId,
		String cliente,
		BigDecimal valor, FormaDePagamento forma, BigDecimal dinheiroRecebido, BigDecimal troco,
		List<AbatimentoDoRecibo> abatimentos, LocalDate emitidoEm, BigDecimal saldoDevedor,
		LocalDate proximoVencimento, BigDecimal valorDoProximoVencimento, boolean estornado, String textoWhatsApp,
		String linkWhatsApp) {
}
