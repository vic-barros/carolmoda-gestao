package br.com.carolmoda.crediario.dto;

/**
 * Dados digitados no cadastro ou na edição de uma cliente, como vieram da tela
 * (CPF e telefone podem vir formatados).
 *
 * @param versao na edição, a versão do cadastro que a tela carregou ({@link ClienteResumo#versao()}); no cadastro, vazio
 */
public record NovosDadosDaCliente(String nome, String cpf, String telefone, String endereco, String observacoes,
		Long versao) {
}
