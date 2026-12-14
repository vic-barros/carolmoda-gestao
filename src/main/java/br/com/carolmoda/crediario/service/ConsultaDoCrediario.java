package br.com.carolmoda.crediario.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.caixa.dto.FormaDePagamento;
import br.com.carolmoda.crediario.dto.ContasAReceber;
import br.com.carolmoda.crediario.dto.FaixaDeAtraso;
import br.com.carolmoda.crediario.dto.PagamentoNoPeriodo;
import br.com.carolmoda.crediario.dto.ParcelaEmAberto;
import br.com.carolmoda.crediario.dto.RecebidoNoDia;
import br.com.carolmoda.crediario.dto.RecebidoPorForma;
import br.com.carolmoda.crediario.dto.SituacaoDaParcela;
import br.com.carolmoda.crediario.model.Cliente;
import br.com.carolmoda.crediario.model.EstornoRecebimento;
import br.com.carolmoda.crediario.model.RecebimentoCrediario;
import br.com.carolmoda.crediario.repository.ClienteRepository;
import br.com.carolmoda.crediario.repository.EstornoRecebimentoRepository;
import br.com.carolmoda.crediario.repository.RecebimentoCrediarioRepository;
import br.com.carolmoda.shared.util.Dinheiro;
import lombok.RequiredArgsConstructor;

/**
 * Totais do crediário para o dashboard e os relatórios (RF32, RF33, RF58). Períodos incluem os dois dias informados.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ConsultaDoCrediario {

	private final RecebimentoCrediarioRepository recebimentos;
	private final EstornoRecebimentoRepository estornos;
	private final ClienteRepository clientes;
	private final CrediarioService crediario;

	/** Pagamentos de crediário que valem (sem os estornados), por dia. */
	public List<RecebidoNoDia> recebidoPorDia(LocalDate de, LocalDate ate) {
		return recebimentos.recebidoPorDia(de.atStartOfDay(), ate.plusDays(1).atStartOfDay()).stream()
				.map(d -> new RecebidoNoDia(d.getData(), d.getQuantidade(), Dinheiro.normalizar(d.getValor()))).toList();
	}

	/** Pagamentos de crediário que valem (sem os estornados), por forma. */
	public List<RecebidoPorForma> recebidoPorForma(LocalDate de, LocalDate ate) {
		return converter(recebimentos.recebidoPorForma(de.atStartOfDay(), ate.plusDays(1).atStartOfDay()));
	}

	/** Tudo o que entrou em pagamentos de crediário no período, inclusive o que foi estornado depois (RF32). */
	public List<RecebidoPorForma> entradasPorForma(LocalDate de, LocalDate ate) {
		return converter(recebimentos.entradasPorForma(de.atStartOfDay(), ate.plusDays(1).atStartOfDay()));
	}

	/** Estornos feitos no período, pela data do estorno (RF32). */
	public List<RecebidoPorForma> estornosPorForma(LocalDate de, LocalDate ate) {
		return converter(recebimentos.estornosPorForma(de.atStartOfDay(), ate.plusDays(1).atStartOfDay()));
	}

	/** Contas a receber hoje: total, vencido, a vencer e faixas de atraso (RF33). */
	public ContasAReceber contasAReceber() {
		LocalDate hoje = LocalDate.now();
		List<ParcelaEmAberto> abertas = crediario.parcelasEmAberto(null, null, null, null);
		Map<String, String> nomes = new LinkedHashMap<>();
		nomes.put("A_VENCER", "A vencer");
		nomes.put("ATE_30_DIAS", "Vencido até 30 dias");
		nomes.put("DE_31_A_60_DIAS", "Vencido de 31 a 60 dias");
		nomes.put("MAIS_DE_60_DIAS", "Vencido há mais de 60 dias");
		Map<String, long[]> contagem = new LinkedHashMap<>();
		Map<String, BigDecimal> valores = new LinkedHashMap<>();
		nomes.keySet().forEach(k -> {
			contagem.put(k, new long[1]);
			valores.put(k, Dinheiro.ZERO);
		});
		for (ParcelaEmAberto p : abertas) {
			String faixa = faixa(p);
			contagem.get(faixa)[0]++;
			valores.merge(faixa, p.saldo(), BigDecimal::add);
		}
		List<FaixaDeAtraso> faixas = nomes.entrySet().stream()
				.map(e -> new FaixaDeAtraso(e.getKey(), e.getValue(), contagem.get(e.getKey())[0], valores.get(e.getKey())))
				.toList();
		BigDecimal aVencer = valores.get("A_VENCER");
		BigDecimal total = Dinheiro.somar(valores.values());
		return new ContasAReceber(hoje, total, total.subtract(aVencer), aVencer, abertas.size(),
				abertas.stream().map(ParcelaEmAberto::clienteId).distinct().count(), faixas);
	}

	private static String faixa(ParcelaEmAberto p) {
		if (p.situacao() != SituacaoDaParcela.VENCIDA) {
			return "A_VENCER";
		}
		if (p.diasDeAtraso() <= 30) {
			return "ATE_30_DIAS";
		}
		return p.diasDeAtraso() <= 60 ? "DE_31_A_60_DIAS" : "MAIS_DE_60_DIAS";
	}

	private static List<RecebidoPorForma> converter(List<RecebimentoCrediarioRepository.PorForma> lista) {
		return lista.stream().map(f -> new RecebidoPorForma(FormaDePagamento.valueOf(f.getForma()), f.getQuantidade(),
				Dinheiro.normalizar(f.getValor()))).toList();
	}


	/** Cada pagamento de crediário recebido no período, estornado depois ou não (exportação do movimento). */
	public List<PagamentoNoPeriodo> pagamentosDoPeriodo(LocalDate de, LocalDate ate) {
		List<RecebimentoCrediario> lista = recebimentos
				.findByRecebidoEmGreaterThanEqualAndRecebidoEmLessThanOrderByRecebidoEmAscIdAsc(de.atStartOfDay(),
						ate.plusDays(1).atStartOfDay());
		var estornados = estornos.findByRecebimentoIdIn(lista.stream().map(RecebimentoCrediario::getId).toList())
				.stream().map(EstornoRecebimento::getRecebimentoId).collect(Collectors.toSet());
		Map<Long, String> nomes = nomesDasClientes(lista.stream().map(RecebimentoCrediario::getClienteId).toList());
		return lista.stream().map(r -> new PagamentoNoPeriodo(r.getId(), r.getRecebidoEm(), r.getClienteId(),
				nomes.get(r.getClienteId()), r.getForma(), r.getValor(), r.getRecebidoPor(),
				estornados.contains(r.getId()), null)).toList();
	}

	/** Cada estorno feito no período, pela data do estorno (exportação do movimento). */
	public List<PagamentoNoPeriodo> estornosDoPeriodo(LocalDate de, LocalDate ate) {
		List<EstornoRecebimento> lista = estornos
				.findByEstornadoEmGreaterThanEqualAndEstornadoEmLessThanOrderByEstornadoEmAscIdAsc(de.atStartOfDay(),
						ate.plusDays(1).atStartOfDay());
		Map<Long, RecebimentoCrediario> porId = recebimentos
				.findAllById(lista.stream().map(EstornoRecebimento::getRecebimentoId).toList()).stream()
				.collect(Collectors.toMap(RecebimentoCrediario::getId, Function.identity()));
		Map<Long, String> nomes = nomesDasClientes(porId.values().stream().map(RecebimentoCrediario::getClienteId).toList());
		return lista.stream().map(e -> {
			RecebimentoCrediario r = porId.get(e.getRecebimentoId());
			return new PagamentoNoPeriodo(r.getId(), e.getEstornadoEm(), r.getClienteId(), nomes.get(r.getClienteId()),
					r.getForma(), r.getValor(), e.getEstornadoPor(), false, e.getMotivo());
		}).toList();
	}

	/** Nome de cada cliente pelo id. */
	public Map<Long, String> nomesDasClientes(Collection<Long> ids) {
		return clientes.findAllById(ids.stream().distinct().toList()).stream()
				.collect(Collectors.toMap(Cliente::getId, Cliente::getNome));
	}

}
