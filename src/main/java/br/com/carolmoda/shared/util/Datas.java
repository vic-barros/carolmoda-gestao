package br.com.carolmoda.shared.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Datas no formato que a usuária lê: 12/12/2026 e 12/12/2026 16:42. */
public final class Datas {

	/** Fuso da loja: o fechamento do dia, os vencimentos e os atrasos dependem dele. */
	public static final ZoneId FUSO_DA_LOJA = ZoneId.of("America/Sao_Paulo");

	private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
	private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

	private Datas() {
	}

	public static String formatar(LocalDate data) {
		return data.format(DATA);
	}

	public static String formatar(LocalDateTime dataHora) {
		return dataHora.format(DATA_HORA);
	}

}
