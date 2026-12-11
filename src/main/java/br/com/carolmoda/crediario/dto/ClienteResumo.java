package br.com.carolmoda.crediario.dto;

import java.time.LocalDateTime;

/**
 * Dados da cliente devolvidos pela API. CPF e telefone vêm só com os dígitos;
 * a formatação para exibir fica com o frontend.
 */
public record ClienteResumo(Long id, String nome, String cpf, String telefone, String endereco,
		String observacoes, boolean ativo, LocalDateTime criadoEm) {
}
