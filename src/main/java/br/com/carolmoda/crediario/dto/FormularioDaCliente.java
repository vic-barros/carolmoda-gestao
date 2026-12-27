package br.com.carolmoda.crediario.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.hibernate.validator.constraints.br.CPF;

public record FormularioDaCliente(
		@NotBlank(message = "Informe o nome.") @Size(max = 120, message = "Use no máximo 120 caracteres.") String nome,
		@CPF(message = "CPF inválido.") String cpf,
		@NotBlank(message = "Informe o telefone.") String telefone,
		@Size(max = 200, message = "Use no máximo 200 caracteres.") String endereco,
		@Size(max = 500, message = "Use no máximo 500 caracteres.") String observacoes,
		// na edição, a versão que a tela carregou (ClienteResumo.versao); no cadastro, vazio
		Long versao) {

	/** CPF em branco quer dizer "sem CPF"; sem isso a validação de CPF recusaria o texto vazio. */
	public FormularioDaCliente {
		if (cpf != null && cpf.isBlank()) {
			cpf = null;
		}
	}

	public NovosDadosDaCliente paraDados() {
		return new NovosDadosDaCliente(nome, cpf, telefone, endereco, observacoes, versao);
	}
}
