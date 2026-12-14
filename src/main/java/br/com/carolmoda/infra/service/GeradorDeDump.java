package br.com.carolmoda.infra.service;

import java.nio.file.Path;

/** Gera a cópia do banco num arquivo. A implementação real é o {@link PgDump}; os testes usam uma falsa. */
public interface GeradorDeDump {

	/** Grava o banco inteiro em {@code destino}. Lança exceção com a mensagem do erro se não conseguir. */
	void gerar(Path destino) throws Exception;

}
