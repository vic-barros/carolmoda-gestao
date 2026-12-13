package br.com.carolmoda.vendas.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import br.com.carolmoda.infra.dto.DadosDaLoja;

/**
 * Comprovante não fiscal da venda (RF16), para imprimir na térmica de 80 mm ou mandar pelo WhatsApp.
 *
 * @param numero         número da venda (o id)
 * @param cliente        nome da cliente; {@code null} em venda sem cliente
 * @param parcelas       parcelas do crediário; vazia quando não houve crediário
 * @param cancelada      a venda foi cancelada depois: o comprovante sai marcado como cancelado
 * @param textoWhatsApp  o comprovante em texto, para mandar à cliente
 * @param linkWhatsApp   abre a conversa com a cliente já com o texto; {@code null} sem cliente com telefone
 */
public record ComprovanteDeVenda(DadosDaLoja loja, Long numero, LocalDateTime data, String atendidaPor, String cliente,
		String descricao, BigDecimal total, List<PagamentoResumo> pagamentos, BigDecimal dinheiroRecebido,
		BigDecimal troco, List<ParcelaDoComprovante> parcelas, boolean cancelada, String textoWhatsApp,
		String linkWhatsApp) {
}
