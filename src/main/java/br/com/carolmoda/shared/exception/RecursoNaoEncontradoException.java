package br.com.carolmoda.shared.exception;

/**
 * Registro procurado que não existe. Vira HTTP 404 na API.
 */
public class RecursoNaoEncontradoException extends RuntimeException {

	public RecursoNaoEncontradoException(String mensagem) {
		super(mensagem);
	}

}
