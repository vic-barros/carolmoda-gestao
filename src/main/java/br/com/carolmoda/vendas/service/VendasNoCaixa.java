package br.com.carolmoda.vendas.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.caixa.dto.FormaDePagamento;
import br.com.carolmoda.caixa.dto.LancamentoDoCaixa;
import br.com.carolmoda.caixa.dto.TipoDeLancamento;
import br.com.carolmoda.caixa.service.FonteDeLancamentos;
import br.com.carolmoda.vendas.dto.DestinoDaDevolucao;
import br.com.carolmoda.vendas.model.SituacaoDaVenda;
import br.com.carolmoda.vendas.repository.DevolucaoRepository;
import br.com.carolmoda.vendas.repository.VendaRepository;
import lombok.RequiredArgsConstructor;

/**
 * Informa ao caixa quanto as vendas concluídas de uma sessão somaram em cada forma de pagamento (RF27),
 * e as devoluções em dinheiro feitas nela. Vendas canceladas ficam de fora.
 */
@Component
@RequiredArgsConstructor
class VendasNoCaixa implements FonteDeLancamentos {

	private final VendaRepository vendas;
	private final DevolucaoRepository devolucoes;

	@Override
	@Transactional(readOnly = true)
	public List<LancamentoDoCaixa> lancamentosDaSessao(Long sessaoId) {
		List<LancamentoDoCaixa> lancamentos = new ArrayList<>(vendas.findBySessaoCaixaIdAndSituacao(sessaoId, SituacaoDaVenda.CONCLUIDA)
				.stream().flatMap(venda -> venda.getPagamentos().stream())
				.map(p -> new LancamentoDoCaixa(TipoDeLancamento.VENDA, p.getForma(), p.getValor())).toList());
		// devoluções em dinheiro saem da gaveta do caixa em que foram feitas (pode ser de venda de outro dia)
		devolucoes.findBySessaoCaixaIdAndDestino(sessaoId, DestinoDaDevolucao.DINHEIRO).forEach(d -> lancamentos
				.add(new LancamentoDoCaixa(TipoDeLancamento.DEVOLUCAO, FormaDePagamento.DINHEIRO, d.getValor().negate())));
		return lancamentos;
	}

}
