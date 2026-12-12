package br.com.carolmoda.vendas.service;

import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.caixa.dto.LancamentoDoCaixa;
import br.com.carolmoda.caixa.dto.TipoDeLancamento;
import br.com.carolmoda.caixa.service.FonteDeLancamentos;
import br.com.carolmoda.vendas.model.SituacaoDaVenda;
import br.com.carolmoda.vendas.repository.VendaRepository;
import lombok.RequiredArgsConstructor;

/**
 * Informa ao caixa quanto as vendas concluídas de uma sessão somaram em cada forma de pagamento (RF27).
 * Vendas canceladas ficam de fora.
 */
@Component
@RequiredArgsConstructor
class VendasNoCaixa implements FonteDeLancamentos {

	private final VendaRepository vendas;

	@Override
	@Transactional(readOnly = true)
	public List<LancamentoDoCaixa> lancamentosDaSessao(Long sessaoId) {
		return vendas.findBySessaoCaixaIdAndSituacao(sessaoId, SituacaoDaVenda.CONCLUIDA).stream()
				.flatMap(venda -> venda.getPagamentos().stream())
				.map(p -> new LancamentoDoCaixa(TipoDeLancamento.VENDA, p.getForma(), p.getValor()))
				.toList();
	}

}
