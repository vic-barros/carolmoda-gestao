package br.com.carolmoda.crediario.dto;

/**
 * Dados digitados no cadastro ou na edição de uma cliente, como vieram da tela
 * (CPF e telefone podem vir formatados).
 */
public record NovosDadosDaCliente(String nome, String cpf, String telefone, String endereco, String observacoes) {
}
