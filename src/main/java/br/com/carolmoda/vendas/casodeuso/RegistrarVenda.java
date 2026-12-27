package br.com.carolmoda.vendas.casodeuso;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.caixa.service.CaixaService;
import br.com.carolmoda.crediario.dto.ContaResumo;
import br.com.carolmoda.crediario.service.ClienteService;
import br.com.carolmoda.crediario.service.CrediarioService;
import br.com.carolmoda.crediario.service.CreditoService;
import br.com.carolmoda.vendas.dto.NovaVenda;
import br.com.carolmoda.vendas.dto.VendaResumo;
import br.com.carolmoda.vendas.model.Pagamento;
import br.com.carolmoda.vendas.model.Venda;
import br.com.carolmoda.vendas.service.ConsultaDeVendas;
import br.com.carolmoda.vendas.service.VendaService;
import lombok.RequiredArgsConstructor;

/**
 * Registra uma venda (RF11–RF13, RF18): confere o caixa aberto, a cliente, as parcelas do crediário e o crédito
 * antes de gravar qualquer coisa. Depois grava a venda, desconta o crédito usado e abre a conta do crediário,
 * tudo na mesma transação: ou fica tudo gravado, ou nada.
 */
@Service
@RequiredArgsConstructor
public class RegistrarVenda {

	private final CaixaService caixa;
	private final ClienteService clientes;
	private final VendaService vendas;
	private final CrediarioService crediario;
	private final CreditoService creditos;

	@Transactional
	public VendaResumo executar(NovaVenda nova) {
		// primeira coisa: trava o caixa, para o crédito e a cliente serem conferidos sem outra operação no meio
		Long sessaoId = caixa.exigirSessaoAberta();
		List<Pagamento> pagamentos = vendas.pagamentos(nova);
		if (nova.clienteId() != null) {
			clientes.exigirAtiva(nova.clienteId());
		}
		Venda venda = vendas.montar(sessaoId, nova, pagamentos);
		BigDecimal aPrazo = venda.valorNoCrediario();
		if (aPrazo.signum() > 0) {
			crediario.conferirPrazos(aPrazo, nova.crediario());
		}
		BigDecimal comCredito = venda.valorEmCreditoDaCliente();
		if (comCredito.signum() > 0) {
			creditos.conferirSaldo(venda.getClienteId(), comCredito);
		}

		vendas.gravar(venda);
		if (comCredito.signum() > 0) {
			creditos.usarEmVenda(venda.getClienteId(), venda.getId(), comCredito);
		}
		ContaResumo conta = aPrazo.signum() > 0
				? crediario.abrirConta(venda.getClienteId(), venda.getId(), aPrazo, nova.crediario())
				: null;
		return ConsultaDeVendas.resumoDaNova(venda, conta);
	}

}
