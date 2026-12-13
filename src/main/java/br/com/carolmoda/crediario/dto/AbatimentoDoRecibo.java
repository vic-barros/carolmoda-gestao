package br.com.carolmoda.crediario.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Uma parcela que o pagamento abateu, como sai no recibo: "1/3 da compra de 30/10, vencimento 30/11". */
public record AbatimentoDoRecibo(int numero, int totalDeParcelas, LocalDate dataDaCompra, LocalDate vencimento,
		BigDecimal valor) {
}
