package br.com.carolmoda.vendas.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.caixa.service.CaixaService;
import br.com.carolmoda.seguranca.service.UsuarioAtual;
import br.com.carolmoda.shared.exception.RecursoNaoEncontradoException;
import br.com.carolmoda.shared.exception.RegraDeNegocioException;
import br.com.carolmoda.shared.util.Dinheiro;
import br.com.carolmoda.shared.util.Texto;
import br.com.carolmoda.vendas.dto.NovaVenda;
import br.com.carolmoda.vendas.dto.PagamentoResumo;
import br.com.carolmoda.vendas.dto.VendaResumo;
import br.com.carolmoda.vendas.dto.VendasDoDia;
import br.com.carolmoda.vendas.model.Pagamento;
import br.com.carolmoda.vendas.model.Venda;
import br.com.carolmoda.vendas.repository.VendaRepository;
import lombok.RequiredArgsConstructor;

/**
 * Lançamento e cancelamento de vendas sem itens (RF11–RF14, fase 1).
 */
@Service
@Transactional
@RequiredArgsConstructor
public class VendaService {

	private final VendaRepository vendas;
	private final CaixaService caixa;
	private final UsuarioAtual usuarioAtual;

	public VendaResumo registrar(NovaVenda nova) {
		Long sessaoId = caixa.exigirSessaoAberta();
		List<Pagamento> pagamentos = nova.pagamentos().stream()
				.map(p -> new Pagamento(p.forma(), Dinheiro.normalizar(p.valor()), p.parcelasNoCartao()))
				.toList();
		Venda venda = new Venda(sessaoId, Dinheiro.normalizar(nova.valorTotal()), Texto.vazioComoNulo(nova.descricao()),
				pagamentos, Dinheiro.normalizar(nova.dinheiroRecebido()), usuarioAtual.obter().id());
		return resumo(vendas.save(venda));
	}

	@Transactional(readOnly = true)
	public VendaResumo obter(Long id) {
		return resumo(buscar(id));
	}

	@Transactional(readOnly = true)
	public VendasDoDia doDia(LocalDate data) {
		List<VendaResumo> lista = vendas
				.findByRegistradaEmGreaterThanEqualAndRegistradaEmLessThanOrderByRegistradaEmDescIdDesc(
						data.atStartOfDay(), data.plusDays(1).atStartOfDay())
				.stream().map(VendaService::resumo).toList();
		List<VendaResumo> concluidas = lista.stream().filter(v -> v.canceladaEm() == null).toList();
		return new VendasDoDia(data, concluidas.size(),
				Dinheiro.somar(concluidas.stream().map(VendaResumo::valorTotal).toList()), lista);
	}

	/**
	 * Cancela uma venda lançada errada. Só vale para vendas do caixa ainda aberto: depois do fechamento
	 * o dia não muda mais (RN10), e a correção passa a ser uma devolução.
	 */
	public VendaResumo cancelar(Long id, String motivo) {
		Venda venda = buscar(id);
		if (venda.estaCancelada()) {
			throw new RegraDeNegocioException("Esta venda já foi cancelada.");
		}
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
		venda.cancelar(usuarioAtual.obter().id(), motivo.strip());
		return resumo(venda);
	}

	private Venda buscar(Long id) {
		return vendas.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Venda não encontrada."));
	}

	static VendaResumo resumo(Venda v) {
		List<PagamentoResumo> pagamentos = v.getPagamentos().stream()
				.map(p -> new PagamentoResumo(p.getForma(), p.getForma().destino(), p.getValor(), p.getParcelasCartao()))
				.toList();
		return new VendaResumo(v.getId(), v.getSessaoCaixaId(), v.getRegistradaEm(), v.getRegistradaPor(),
				v.getValorTotal(), v.getDescricao(), pagamentos, v.getDinheiroRecebido(), v.getTroco(),
				v.getSituacao().name(), v.getCanceladaEm(), v.getCanceladaPor(), v.getMotivoCancelamento());
	}

}
