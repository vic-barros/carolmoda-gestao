package br.com.carolmoda.crediario.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import br.com.carolmoda.caixa.dto.FormaDePagamento;

/**
 * Um pagamento de crediário ou um estorno, como entra no movimento do dia (exportação do movimento).
 *
 * @param em              quando o pagamento foi recebido, ou quando o estorno foi feito
 * @param feitoPor        quem recebeu ou quem estornou
 * @param estornadoDepois só nos pagamentos: foi estornado depois (o estorno sai no dia em que foi feito)
 * @param motivoDoEstorno só nos estornos
 */
public record PagamentoNoPeriodo(Long recebimentoId, LocalDateTime em, Long clienteId, String cliente,
		FormaDePagamento forma, BigDecimal valor, Long feitoPor, boolean estornadoDepois, String motivoDoEstorno) {
}
