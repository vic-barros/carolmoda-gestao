package br.com.carolmoda.crediario.casodeuso;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.caixa.dto.FormaDePagamento;
import br.com.carolmoda.caixa.service.CaixaService;
import br.com.carolmoda.crediario.dto.NovoRecebimento;
import br.com.carolmoda.crediario.dto.RecebimentoResumo;
import br.com.carolmoda.crediario.service.ClienteService;
import br.com.carolmoda.crediario.service.CrediarioService;
import br.com.carolmoda.crediario.service.CreditoService;
import br.com.carolmoda.shared.util.Dinheiro;
import lombok.RequiredArgsConstructor;

/**
 * Recebe um pagamento de crediário (RF19, RF20): confere a cliente, o crédito (se ela paga com ele) e o caixa aberto,
 * grava o pagamento abatendo das parcelas e, se foi com crédito, desconta do saldo dela. Tudo ou nada.
 */
@Service
@RequiredArgsConstructor
public class ReceberPagamento {

	private final ClienteService clientes;
	private final CreditoService creditos;
	private final CrediarioService crediario;
	private final CaixaService caixa;

	@Transactional
	public RecebimentoResumo executar(Long clienteId, NovoRecebimento novo) {
		caixa.travarSessaoAberta();
		clientes.buscarEntidade(clienteId);
		boolean comCredito = novo.forma() == FormaDePagamento.CREDITO_DA_CLIENTE;
		if (comCredito) {
			creditos.conferirSaldo(clienteId, Dinheiro.normalizar(novo.valor()));
		}
		crediario.exigirFormaDeRecebimento(novo.forma());
		Long sessaoId = caixa.exigirSessaoAberta();
		RecebimentoResumo recebimento = crediario.receber(clienteId, sessaoId, novo);
		if (comCredito) {
			creditos.usarEmPagamento(clienteId, recebimento.id(), recebimento.valor());
		}
		return recebimento;
	}

}
