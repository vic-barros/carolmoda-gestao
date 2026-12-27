package br.com.carolmoda.crediario.dto;

import java.time.LocalDateTime;

/**
 * Dados da cliente devolvidos pela API. CPF e telefone vêm só com os dígitos;
 * a formatação para exibir fica com o frontend.
 *
 * @param familiaId ficha de família de que a cliente faz parte; {@code null} quando não faz parte de nenhuma
 * @param versao    versão do cadastro; a tela de edição devolve ao salvar, para não apagar a alteração de outra pessoa
 */
public record ClienteResumo(Long id, String nome, String cpf, String telefone, String endereco,
		String observacoes, boolean ativo, LocalDateTime criadoEm, Long familiaId, long versao) {
}
