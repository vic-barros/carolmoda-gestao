package br.com.carolmoda.infra.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record NovaConfiguracaoDaLoja(
		@NotBlank(message = "Informe o nome da loja.") @Size(max = 100, message = "Use no máximo 100 caracteres.") String nomeDaLoja,
		@Size(max = 150, message = "Use no máximo 150 caracteres.") String razaoSocial,
		String cnpj,
		@Size(max = 200, message = "Use no máximo 200 caracteres.") String endereco,
		String telefone,
		@Size(max = 100, message = "Use no máximo 100 caracteres.") String chavePix,
		@NotNull(message = "Informe com quantos dias de antecedência avisar.")
		@Min(value = 0, message = "Use de 0 a 15 dias.") @Max(value = 15, message = "Use de 0 a 15 dias.") Integer diasDeAntecedencia,
		@NotBlank(message = "Informe o texto do lembrete.") @Size(max = 500, message = "Use no máximo 500 caracteres.") String textoLembreteAVencer,
		@NotBlank(message = "Informe o texto do lembrete.") @Size(max = 500, message = "Use no máximo 500 caracteres.") String textoLembreteVencida,
		@Size(max = 300, message = "Use no máximo 300 caracteres.") String rodapeDoComprovante,
		// opcional: sem ele, mantém o prazo atual
		@Min(value = 0, message = "Use de 0 a 90 dias.") @Max(value = 90, message = "Use de 0 a 90 dias.") Integer prazoTrocaDias,
		// a versão que a tela carregou; sem ela, não confere
		Long versao) {
}
