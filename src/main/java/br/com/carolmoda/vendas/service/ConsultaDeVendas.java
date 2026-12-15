package br.com.carolmoda.vendas.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.caixa.dto.FormaDePagamento;
import br.com.carolmoda.shared.util.Dinheiro;
import br.com.carolmoda.vendas.dto.DevolucaoResumo;
import br.com.carolmoda.vendas.dto.ResumoDeVendas;
import br.com.carolmoda.vendas.dto.TotalDoDia;
import br.com.carolmoda.vendas.dto.TotalPorFormaDeVenda;
import br.com.carolmoda.vendas.dto.TotalPorUsuaria;
import br.com.carolmoda.vendas.repository.DevolucaoRepository;
import br.com.carolmoda.vendas.repository.VendaRepository;
import lombok.RequiredArgsConstructor;

/**
 * Totais de vendas para o dashboard e os relatórios (RF31, RF58–RF62). Os períodos incluem os dois dias informados.
 * Só vendas concluídas entram nos totais.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ConsultaDeVendas {

	private final VendaRepository vendas;
	private final DevolucaoRepository devolucoes;

	/** Cada devolução feita no período, pela data da devolução (movimento e exportação). */
	public List<DevolucaoResumo> devolucoesDoPeriodo(LocalDate de, LocalDate ate) {
		return devolucoes.findByRegistradaEmGreaterThanEqualAndRegistradaEmLessThanOrderByRegistradaEmAscIdAsc(
				de.atStartOfDay(), ate.plusDays(1).atStartOfDay()).stream().map(d -> VendaService.resumo(d, null)).toList();
	}

	/** Só os dias que tiveram venda, em ordem. */
	public List<TotalDoDia> porDia(LocalDate de, LocalDate ate) {
		return vendas.totaisPorDia(de.atStartOfDay(), ate.plusDays(1).atStartOfDay()).stream()
				.map(d -> new TotalDoDia(d.getData(), d.getQuantidade(), Dinheiro.normalizar(d.getTotal()))).toList();
	}

	public List<TotalPorFormaDeVenda> porForma(LocalDate de, LocalDate ate) {
		return vendas.totaisPorForma(de.atStartOfDay(), ate.plusDays(1).atStartOfDay()).stream()
				.map(f -> new TotalPorFormaDeVenda(FormaDePagamento.valueOf(f.getForma()), f.getQuantidade(),
						Dinheiro.normalizar(f.getValor())))
				.toList();
	}

	public List<TotalPorUsuaria> porUsuaria(LocalDate de, LocalDate ate) {
		return vendas.totaisPorUsuaria(de.atStartOfDay(), ate.plusDays(1).atStartOfDay()).stream()
				.map(u -> new TotalPorUsuaria(u.getUsuaria(), u.getQuantidade(), Dinheiro.normalizar(u.getTotal()))).toList();
	}

	public ResumoDeVendas resumo(LocalDate de, LocalDate ate) {
		long quantidade = 0;
		long canceladas = 0;
		var total = Dinheiro.ZERO;
		var cancelado = Dinheiro.ZERO;
		for (VendaRepository.PorSituacao s : vendas.totaisPorSituacao(de.atStartOfDay(), ate.plusDays(1).atStartOfDay())) {
			if ("CONCLUIDA".equals(s.getSituacao())) {
				quantidade = s.getQuantidade();
				total = Dinheiro.normalizar(s.getTotal());
			}
			else {
				canceladas = s.getQuantidade();
				cancelado = Dinheiro.normalizar(s.getTotal());
			}
		}
		return new ResumoDeVendas(quantidade, total, canceladas, cancelado);
	}

}
