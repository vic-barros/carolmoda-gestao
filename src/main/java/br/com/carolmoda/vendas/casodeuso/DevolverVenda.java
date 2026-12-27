package br.com.carolmoda.vendas.casodeuso;

import java.math.BigDecimal;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.caixa.service.CaixaService;
import br.com.carolmoda.crediario.service.ClienteService;
import br.com.carolmoda.crediario.service.CreditoService;
import br.com.carolmoda.infra.service.ConfiguracaoService;
import br.com.carolmoda.shared.exception.RegraDeNegocioException;
import br.com.carolmoda.shared.util.Dinheiro;
import br.com.carolmoda.vendas.dto.DestinoDaDevolucao;
import br.com.carolmoda.vendas.dto.DevolucaoResumo;
import br.com.carolmoda.vendas.dto.NovaDevolucao;
import br.com.carolmoda.vendas.model.Devolucao;
import br.com.carolmoda.vendas.model.Venda;
import br.com.carolmoda.vendas.service.VendaService;
import lombok.RequiredArgsConstructor;

/**
 * Devolve uma venda, toda ou parte (RF15). A usuária escolhe se o valor sai da gaveta (dinheiro) ou vira crédito no
 * cadastro da cliente (RF51, RN15). Só dentro do prazo de troca das configurações (RN22).
 */
@Service
@RequiredArgsConstructor
public class DevolverVenda {

	private final VendaService vendas;
	private final ConfiguracaoService configuracoes;
	private final CaixaService caixa;
	private final ClienteService clientes;
	private final CreditoService creditos;

	@Transactional
	public DevolucaoResumo executar(Long vendaId, NovaDevolucao nova) {
		caixa.travarSessaoAberta();
		Venda venda = vendas.travar(vendaId);
		BigDecimal valor = vendas.conferirDevolucao(venda, nova.valor(), configuracoes.prazoTrocaDias());

		if (nova.destino() == DestinoDaDevolucao.DINHEIRO) {
			vendas.exigirDevolucaoEmDinheiroPermitida(venda);
			Long sessaoId = caixa.exigirSessaoAberta();
			BigDecimal naGaveta = caixa.dinheiroEsperadoNaGaveta(sessaoId);
			if (valor.compareTo(naGaveta) > 0) {
				throw new RegraDeNegocioException(("Não há dinheiro suficiente na gaveta para devolver %s (esperado na gaveta: %s). "
						+ "Registre um suprimento ou devolva em crédito.").formatted(Dinheiro.formatar(valor),
								Dinheiro.formatar(naGaveta)));
			}
			return VendaService.resumo(vendas.devolverEmDinheiro(vendaId, valor, nova.motivo(), sessaoId), null);
		}

		Long clienteId = venda.getClienteId() != null ? venda.getClienteId() : nova.clienteId();
		if (clienteId == null) {
			throw new RegraDeNegocioException("Esta venda foi sem cliente. Escolha a cliente que vai ficar com o crédito.");
		}
		clientes.exigirAtiva(clienteId);
		Devolucao devolucao = vendas.devolverEmCredito(vendaId, valor, nova.motivo(), clienteId);
		return VendaService.resumo(devolucao, creditos.creditarDevolucao(clienteId, valor, devolucao.getId(), vendaId));
	}

}
