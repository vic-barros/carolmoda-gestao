package br.com.carolmoda.shared.exception;

/**
 * Violação de uma regra de negócio. A mensagem é mostrada para a usuária, então deve
 * ser clara e em português. Vira HTTP 422 na API.
 */
public class RegraDeNegocioException extends RuntimeException {

	public RegraDeNegocioException(String mensagem) {
		super(mensagem);
	}

}
