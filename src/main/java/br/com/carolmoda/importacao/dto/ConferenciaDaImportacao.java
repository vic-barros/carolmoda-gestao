package br.com.carolmoda.importacao.dto;

import java.math.BigDecimal;
import java.util.List;

import br.com.carolmoda.crediario.dto.ConferenciaDaFicha.ErroDeLinha;

/**
 * O resultado da conferência da planilha, antes de gravar (RF37). Só dá para importar quando não há erros.
 *
 * @param linhas linhas com dados (sem contar os títulos e as linhas em branco)
 * @param erros  problemas com a linha e a coluna da planilha; linha nula vale para a planilha toda
 */
public record ConferenciaDaImportacao(String arquivo, boolean podeImportar, int linhas, int compras,
		BigDecimal valorTotal, BigDecimal valorVencido, int clientesNovas, int clientesExistentes, int familiasNovas,
		List<ErroDeLinha> erros, List<FichaConferida> fichas) {
}
