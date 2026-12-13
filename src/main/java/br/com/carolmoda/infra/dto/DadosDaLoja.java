package br.com.carolmoda.infra.dto;

/**
 * Cabeçalho e rodapé do comprovante e do recibo (RF16, RF23), tirados das configurações da loja.
 */
public record DadosDaLoja(String nomeDaLoja, String razaoSocial, String cnpj, String endereco, String telefone,
		String rodapeDoComprovante) {
}
