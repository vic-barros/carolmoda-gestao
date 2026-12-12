package br.com.carolmoda.crediario.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.caixa.dto.LancamentoDoCaixa;
import br.com.carolmoda.caixa.dto.TipoDeLancamento;
import br.com.carolmoda.caixa.service.FonteDeLancamentos;
import br.com.carolmoda.crediario.model.EstornoRecebimento;
import br.com.carolmoda.crediario.repository.EstornoRecebimentoRepository;
import br.com.carolmoda.crediario.repository.RecebimentoCrediarioRepository;
import lombok.RequiredArgsConstructor;

/**
 * Informa ao caixa os pagamentos de crediário recebidos numa sessão (RF27). Entram no caixa, mas não são
 * venda (RN04). Um estorno feito na sessão entra com valor negativo, na forma do recebimento estornado.
 */
@Component
@RequiredArgsConstructor
class RecebimentosNoCaixa implements FonteDeLancamentos {

	private final RecebimentoCrediarioRepository recebimentos;
	private final EstornoRecebimentoRepository estornos;

	@Override
	@Transactional(readOnly = true)
	public List<LancamentoDoCaixa> lancamentosDaSessao(Long sessaoId) {
		List<LancamentoDoCaixa> lancamentos = new ArrayList<>();
		recebimentos.findBySessaoCaixaId(sessaoId).forEach(r -> lancamentos
				.add(new LancamentoDoCaixa(TipoDeLancamento.RECEBIMENTO_CREDIARIO, r.getForma(), r.getValor())));
		List<EstornoRecebimento> estornados = estornos.findBySessaoCaixaId(sessaoId);
		if (!estornados.isEmpty()) {
			recebimentos.findAllById(estornados.stream().map(EstornoRecebimento::getRecebimentoId).toList())
					.forEach(r -> lancamentos.add(new LancamentoDoCaixa(TipoDeLancamento.RECEBIMENTO_CREDIARIO,
							r.getForma(), r.getValor().negate())));
		}
		return lancamentos;
	}

}
