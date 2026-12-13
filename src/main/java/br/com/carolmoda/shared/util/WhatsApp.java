package br.com.carolmoda.shared.util;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Links "clique para conversar" do WhatsApp (wa.me): abrem a conversa com a mensagem já escrita, e quem envia é a
 * usuária, pelo WhatsApp da loja. Não usa a API do WhatsApp.
 */
public final class WhatsApp {

	private WhatsApp() {
	}

	/**
	 * @param telefone só os dígitos, com DDD (10 ou 11); {@code null} quando a cliente não tem telefone
	 * @return o link, ou {@code null} sem telefone
	 */
	public static String link(String telefone, String mensagem) {
		if (telefone == null || telefone.isBlank()) {
			return null;
		}
		String texto = URLEncoder.encode(mensagem, StandardCharsets.UTF_8).replace("+", "%20");
		return "https://wa.me/55" + telefone + "?text=" + texto;
	}

}
