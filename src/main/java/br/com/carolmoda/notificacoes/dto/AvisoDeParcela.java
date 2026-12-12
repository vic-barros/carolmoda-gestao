package br.com.carolmoda.notificacoes.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import br.com.carolmoda.crediario.dto.SituacaoDaParcela;

/**
 * Uma parcela no painel de vencimentos (RF39), com o lembrete pronto para o WhatsApp (RF42).
 *
 * @param diasDeAtraso     dias desde o vencimento (só nas vencidas)
 * @param diasParaVencer   dias até o vencimento (0 na que vence hoje; só nas que não venceram)
 * @param ultimoLembreteEm quando o último lembrete desta parcela foi aberto no WhatsApp; {@code null} se nunca
 * @param mensagem         texto do lembrete, montado com o modelo das configurações
 * @param linkWhatsApp     abre a conversa com a cliente já com a mensagem escrita
 */
public record AvisoDeParcela(Long parcelaId, Long contaId, Long clienteId, String nomeDaCliente, String telefone,
		int numero, int totalDeParcelas, LocalDate vencimento, BigDecimal saldo, SituacaoDaParcela situacao,
		long diasDeAtraso, long diasParaVencer, LocalDateTime ultimoLembreteEm, String mensagem, String linkWhatsApp) {
}
