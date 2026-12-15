package br.com.carolmoda.crediario.dto;

import java.util.List;

/**
 * Uma cliente da planilha das fichas em papel, com todas as compras dela (RF37).
 * Telefone e CPF já vêm só com dígitos; CPF, endereço e família podem ser {@code null}.
 */
public record FichaDoPapel(String nome, String telefone, String cpf, String endereco, String familia,
		List<CompraDoPapel> compras) {

	/** Primeira linha da planilha em que a cliente aparece. */
	public int primeiraLinha() {
		return compras.getFirst().linha();
	}
}
