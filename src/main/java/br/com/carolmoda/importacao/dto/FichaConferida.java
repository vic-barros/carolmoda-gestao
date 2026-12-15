package br.com.carolmoda.importacao.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Uma cliente da planilha, como vai entrar no sistema.
 *
 * @param clienteId     cliente já cadastrada que recebe as compras; {@code null} quando vai ser cadastrada
 * @param nomeNoSistema nome da cliente já cadastrada
 * @param linhas        linhas da planilha que são desta cliente
 * @param vencido       parte do valor em aberto que já venceu
 * @param temErro       alguma linha desta cliente tem erro
 */
public record FichaConferida(String nome, String telefone, String cpf, String familia, boolean familiaNova,
		Long clienteId, String nomeNoSistema, List<Integer> linhas, int compras, BigDecimal valorEmAberto,
		BigDecimal vencido, LocalDate proximoVencimento, List<String> avisos, boolean temErro) {
}
