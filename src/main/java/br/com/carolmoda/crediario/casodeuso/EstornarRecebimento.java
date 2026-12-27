package br.com.carolmoda.crediario.casodeuso;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.caixa.dto.FormaDePagamento;
import br.com.carolmoda.caixa.service.CaixaService;
import br.com.carolmoda.crediario.dto.RecebimentoResumo;
import br.com.carolmoda.crediario.model.RecebimentoCrediario;
import br.com.carolmoda.crediario.service.CrediarioService;
import br.com.carolmoda.crediario.service.CreditoService;
import br.com.carolmoda.shared.exception.RegraDeNegocioException;
import br.com.carolmoda.shared.util.Dinheiro;
import lombok.RequiredArgsConstructor;

/**
 * Estorna um pagamento de crediário lançado errado. O valor sai do caixa aberto agora, mesmo que o pagamento seja de um
 * dia já fechado (RN10); se foi em dinheiro, a gaveta precisa ter o valor. Pago com crédito, o crédito volta para a
 * cliente. Para corrigir, estorne e lance o pagamento certo.
 */
@Service
@RequiredArgsConstructor
public class EstornarRecebimento {

	private final CrediarioService crediario;
	private final CreditoService creditos;
	private final CaixaService caixa;

	@Transactional
	public RecebimentoResumo executar(Long recebimentoId, String motivo) {
		caixa.travarSessaoAberta();
		RecebimentoCrediario recebimento = crediario.recebimentoParaEstornar(recebimentoId);
		Long sessaoId = caixa.exigirSessaoAberta();
		if (recebimento.getForma() == FormaDePagamento.DINHEIRO) {
			var naGaveta = caixa.dinheiroEsperadoNaGaveta(sessaoId);
			if (recebimento.getValor().compareTo(naGaveta) > 0) {
				throw new RegraDeNegocioException(("Não há dinheiro suficiente na gaveta para estornar %s "
						+ "(esperado na gaveta: %s). Registre um suprimento antes.")
						.formatted(Dinheiro.formatar(recebimento.getValor()), Dinheiro.formatar(naGaveta)));
			}
		}
		RecebimentoResumo estornado = crediario.estornar(recebimento, sessaoId, motivo);
		if (recebimento.getForma() == FormaDePagamento.CREDITO_DA_CLIENTE) {
			creditos.devolverDoPagamentoEstornado(recebimentoId);
		}
		return estornado;
	}

}
