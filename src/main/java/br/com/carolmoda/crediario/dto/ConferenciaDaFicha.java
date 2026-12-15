package br.com.carolmoda.crediario.dto;

import java.util.List;

/**
 * O que vai acontecer com uma ficha do papel ao importar, conferido contra o que já está cadastrado.
 *
 * @param clienteId       cliente já cadastrada que vai receber as compras; {@code null} quando é uma cliente nova
 * @param nomeNoSistema   nome da cliente já cadastrada (pode ser diferente do da planilha)
 * @param familiaNova     {@code true} quando a família da planilha ainda não existe e vai ser criada
 * @param avisos          o que a usuária precisa saber, mas não impede a importação
 * @param erros           o que impede a importação, com a linha da planilha
 */
public record ConferenciaDaFicha(Long clienteId, String nomeNoSistema, boolean familiaNova, List<String> avisos,
		List<ErroDeLinha> erros) {

	/** Um problema numa linha da planilha. {@code linha} nulo: vale para a planilha toda. */
	public record ErroDeLinha(Integer linha, String coluna, String mensagem) {
	}
}
