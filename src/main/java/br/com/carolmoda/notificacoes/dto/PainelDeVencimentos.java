package br.com.carolmoda.notificacoes.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Painel de vencimentos da tela inicial (RF39).
 *
 * @param vencidas           da mais atrasada para a mais recente
 * @param aVencer            vencem nos próximos {@code diasDeAntecedencia} dias
 * @param contador           o mesmo número do contador do topo das telas (RF40)
 */
public record PainelDeVencimentos(LocalDate data, int diasDeAntecedencia, List<AvisoDeParcela> vencidas,
		List<AvisoDeParcela> vencemHoje, List<AvisoDeParcela> aVencer, BigDecimal totalVencido,
		BigDecimal totalVenceHoje, BigDecimal totalAVencer, ContadorDeAvisos contador) {
}
