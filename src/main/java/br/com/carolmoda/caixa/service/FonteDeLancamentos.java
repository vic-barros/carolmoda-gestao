package br.com.carolmoda.caixa.service;

import java.util.List;

import br.com.carolmoda.caixa.dto.LancamentoDoCaixa;

/**
 * Implementada pelos módulos que recebem dinheiro (vendas e, depois, crediário) para informar ao caixa
 * quanto entrou em cada forma de pagamento numa sessão (RF27).
 * <p>
 * Assim o caixa calcula o fechamento sem depender desses módulos: são eles que dependem do caixa.
 */
public interface FonteDeLancamentos {

	/** Totais por tipo e forma de pagamento da sessão; lançamentos cancelados ficam de fora. */
	List<LancamentoDoCaixa> lancamentosDaSessao(Long sessaoId);

}
