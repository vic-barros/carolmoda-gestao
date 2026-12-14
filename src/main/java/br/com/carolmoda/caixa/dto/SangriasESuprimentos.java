package br.com.carolmoda.caixa.dto;

import java.math.BigDecimal;

public record SangriasESuprimentos(long quantidadeDeSangrias, BigDecimal sangrias, long quantidadeDeSuprimentos,
		BigDecimal suprimentos) {
}
