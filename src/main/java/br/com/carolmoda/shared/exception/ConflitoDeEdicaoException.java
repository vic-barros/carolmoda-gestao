package br.com.carolmoda.shared.exception;

/**
 * O cadastro foi alterado por outra pessoa depois que a tela o carregou (HTTP 409). Quem recebe recarrega a tela e
 * refaz a alteração em cima dos dados novos.
 */
public class ConflitoDeEdicaoException extends RuntimeException {

	public static final String MENSAGEM = "Outra pessoa alterou este cadastro enquanto você editava. "
			+ "Recarregue a página para ver os dados novos e faça a alteração de novo.";

	public ConflitoDeEdicaoException() {
		super(MENSAGEM);
	}

	/** Confere a versão que veio da tela com a do banco; sem versão (telas antigas), não confere. */
	public static void conferir(Long versaoDaTela, long versaoAtual) {
		if (versaoDaTela != null && versaoDaTela != versaoAtual) {
			throw new ConflitoDeEdicaoException();
		}
	}

}
