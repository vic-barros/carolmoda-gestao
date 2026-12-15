package br.com.carolmoda.crediario.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Uma compra anotada numa ficha em papel, já lida e conferida (RF37).
 *
 * @param linha         número da linha na planilha, para apontar erros
 * @param valorEmAberto o que a cliente ainda deve desta compra
 * @param vencimento    quando vence o que ela deve
 */
public record CompraDoPapel(int linha, LocalDate dataDaCompra, String descricao, BigDecimal valorEmAberto,
		LocalDate vencimento) {
}
