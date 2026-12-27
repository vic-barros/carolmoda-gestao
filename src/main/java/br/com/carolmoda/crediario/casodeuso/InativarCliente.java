package br.com.carolmoda.crediario.casodeuso;

import java.math.BigDecimal;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.caixa.service.CaixaService;
import br.com.carolmoda.crediario.service.ClienteService;
import br.com.carolmoda.crediario.service.CrediarioService;
import br.com.carolmoda.shared.exception.RegraDeNegocioException;
import br.com.carolmoda.shared.util.Dinheiro;
import lombok.RequiredArgsConstructor;

/** Inativa a cliente, desde que ela não deva nada no crediário (RN19). */
@Service
@RequiredArgsConstructor
public class InativarCliente {

	private final CaixaService caixa;
	private final ClienteService clientes;
	private final CrediarioService crediario;

	/** Trava o caixa antes de conferir a dívida: uma venda no crediário para ela não entra no meio da conferência. */
	@Transactional
	public void executar(Long clienteId) {
		caixa.travarSessaoAberta();
		clientes.buscarEntidade(clienteId);
		BigDecimal saldo = crediario.saldoDevedor(clienteId);
		if (saldo.signum() > 0) {
			throw new RegraDeNegocioException("Esta cliente deve %s no crediário e não pode ser inativada."
					.formatted(Dinheiro.formatar(saldo)));
		}
		clientes.inativar(clienteId);
	}

}
