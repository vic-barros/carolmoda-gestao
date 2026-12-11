package br.com.carolmoda.shared.dto;

import java.util.Map;

/**
 * Formato único das respostas de erro da API.
 *
 * @param mensagem texto para mostrar à usuária
 * @param campos   erros de validação por campo (vazio quando o erro não é de um campo)
 */
public record ErroApi(String mensagem, Map<String, String> campos) {

	public static ErroApi de(String mensagem) {
		return new ErroApi(mensagem, Map.of());
	}

}
