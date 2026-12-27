package br.com.carolmoda.infra.service;

/**
 * Programa externo de mentira para testar o {@link ProcessoComLimite} sem depender do sistema operacional:
 * {@code dorme <segundos>} fica parado; {@code fala <texto> <codigo>} escreve o texto e sai com o código.
 */
public final class ProgramaDeTeste {

	private ProgramaDeTeste() {
	}

	public static void main(String[] args) throws Exception {
		if (args[0].equals("dorme")) {
			Thread.sleep(Long.parseLong(args[1]) * 1000);
			return;
		}
		System.out.println(args[1]);
		System.exit(Integer.parseInt(args[2]));
	}

}
