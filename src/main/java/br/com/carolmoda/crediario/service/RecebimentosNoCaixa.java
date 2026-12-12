package br.com.carolmoda.crediario.service;

import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.caixa.dto.LancamentoDoCaixa;
import br.com.carolmoda.caixa.dto.TipoDeLancamento;
import br.com.carolmoda.caixa.service.FonteDeLancamentos;
import br.com.carolmoda.crediario.repository.RecebimentoCrediarioRepository;
import lombok.RequiredArgsConstructor;

/**
 * Informa ao caixa os pagamentos de crediário recebidos numa sessão (RF27). Entram no caixa, mas não são
 * venda (RN04).
 */
@Component
@RequiredArgsConstructor
class RecebimentosNoCaixa implements FonteDeLancamentos {

	private final RecebimentoCrediarioRepository recebimentos;

	@Override
	@Transactional(readOnly = true)
	public List<LancamentoDoCaixa> lancamentosDaSessao(Long sessaoId) {
		return recebimentos.findBySessaoCaixaId(sessaoId).stream()
				.map(r -> new LancamentoDoCaixa(TipoDeLancamento.RECEBIMENTO_CREDIARIO, r.getForma(), r.getValor()))
				.toList();
	}

}
