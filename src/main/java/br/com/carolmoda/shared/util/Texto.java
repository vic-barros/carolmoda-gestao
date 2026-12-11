package br.com.carolmoda.shared.util;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Utilitários de texto usados em buscas e documentos.
 */
public final class Texto {

	private Texto() {
	}

	/** "José  da SILVA " vira "jose da silva": minúsculas, sem acentos e com espaços simples. */
	public static String paraBusca(String texto) {
		if (texto == null) {
			return "";
		}
		String semAcentos = Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
		return semAcentos.toLowerCase(Locale.ROOT).strip().replaceAll("\\s+", " ");
	}

	/** Mantém só os dígitos: "(79) 99812-4410" vira "79998124410". */
	public static String somenteDigitos(String texto) {
		return texto == null ? "" : texto.replaceAll("\\D", "");
	}

	/** Devolve null para textos vazios ou só com espaços; caso contrário, o texto sem espaços nas pontas. */
	public static String vazioComoNulo(String texto) {
		return texto == null || texto.isBlank() ? null : texto.strip();
	}

}
