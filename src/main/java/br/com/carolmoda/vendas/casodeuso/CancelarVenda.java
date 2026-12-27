package br.com.carolmoda.vendas.casodeuso;

import java.math.BigDecimal;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.caixa.service.CaixaService;
import br.com.carolmoda.crediario.service.CrediarioService;
import br.com.carolmoda.crediario.service.CreditoService;
import br.com.carolmoda.shared.exception.RegraDeNegocioException;
import br.com.carolmoda.shared.util.Dinheiro;
import br.com.carolmoda.vendas.dto.VendaResumo;
import br.com.carolmoda.vendas.model.Venda;
import br.com.carolmoda.vendas.service.ConsultaDeVendas;
import br.com.carolmoda.vendas.service.VendaService;
import lombok.RequiredArgsConstructor;

/**
 * Cancela uma venda lançada errada (RF14). Só vale para vendas do caixa ainda aberto: depois do fechamento o dia não
 * muda mais (RN10), e a correção passa a ser uma devolução. O dinheiro sai da gaveta, a conta do crediário é
 * cancelada e o crédito usado volta para a cliente.
 */
@Service
@RequiredArgsConstructor
public class CancelarVenda {

	private final VendaService vendas;
	private final CaixaService caixa;
	private final CrediarioService crediario;
	private final CreditoService creditos;
	private final ConsultaDeVendas consulta;

	@Transactional
	public VendaResumo executar(Long vendaId, String motivo) {
		caixa.travarSessaoAberta();
		Venda venda = vendas.travar(vendaId);
		vendas.exigirCancelavel(venda);
		if (!caixa.estaAberta(venda.getSessaoCaixaId())) {
			throw new RegraDeNegocioException(
					"Esta venda é de um caixa já fechado e não pode mais ser cancelada. Faça uma devolução.");
		}
		Long sessaoId = caixa.exigirSessaoAberta();
		BigDecimal aDevolver = venda.valorEmDinheiro();
		BigDecimal naGaveta = caixa.dinheiroEsperadoNaGaveta(sessaoId);
		if (aDevolver.compareTo(naGaveta) > 0) {
			throw new RegraDeNegocioException(("Não há dinheiro suficiente na gaveta para devolver %s (esperado na gaveta: %s). "
					+ "Registre um suprimento antes de cancelar.").formatted(Dinheiro.formatar(aDevolver),
							Dinheiro.formatar(naGaveta)));
		}
		if (venda.valorNoCrediario().signum() > 0) {
			crediario.cancelarContaDaVenda(venda.getId());
		}
		if (venda.valorEmCreditoDaCliente().signum() > 0) {
			creditos.devolverDaVendaCancelada(venda.getId());
		}
		vendas.cancelar(venda, motivo);
		return consulta.resumo(venda);
	}

}
