package br.com.carolmoda.crediario.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import br.com.carolmoda.crediario.dto.AbatimentoResumo;
import br.com.carolmoda.crediario.dto.ContaResumo;
import br.com.carolmoda.crediario.dto.ParcelaResumo;
import br.com.carolmoda.crediario.dto.RecebimentoResumo;
import br.com.carolmoda.crediario.dto.SituacaoDaParcela;
import br.com.carolmoda.crediario.model.ContaCrediario;
import br.com.carolmoda.crediario.model.EstornoRecebimento;
import br.com.carolmoda.crediario.model.Parcela;
import br.com.carolmoda.crediario.model.RecebimentoCrediario;
import br.com.carolmoda.crediario.repository.RecebimentoCrediarioRepository;
import br.com.carolmoda.shared.util.Dinheiro;

/**
 * Contas do crediário que servem para gravar ({@link CrediarioService}) e para mostrar ({@link ConsultaDoCrediario}):
 * saldo de cada parcela, situação, resumos e a ordem em que as parcelas são abatidas. Nada aqui grava.
 * <p>
 * O que já foi pago de cada parcela é sempre a soma dos abatimentos; nada é guardado como "saldo"
 * para não precisar ser atualizado.
 */
final class ResumosDoCrediario {

	/** Ordem de abatimento (RN06): o vencimento mais antigo primeiro e, no empate, a compra mais antiga. */
	static final Comparator<Parcela> MAIS_ANTIGA_PRIMEIRO = Comparator.comparing(Parcela::getVencimento)
			.thenComparing(p -> p.getConta().getDataDaCompra())
			.thenComparing(p -> p.getConta().getCriadaEm())
			.thenComparing(p -> p.getConta().getId())
			.thenComparingInt(Parcela::getNumero);

	private ResumosDoCrediario() {
	}

	/** O que já foi pago de cada parcela (pagamentos estornados não contam), numa consulta só. */
	static Map<Long, BigDecimal> pagoPorParcela(RecebimentoCrediarioRepository recebimentos, List<Parcela> lista) {
		if (lista.isEmpty()) {
			return Map.of();
		}
		Map<Long, BigDecimal> pago = new HashMap<>();
		recebimentos.pagoPorParcela(lista.stream().map(Parcela::getId).toList())
				.forEach(p -> pago.put(p.getParcelaId(), p.getPago()));
		return pago;
	}

	static BigDecimal saldo(Parcela parcela, Map<Long, BigDecimal> pago) {
		return parcela.getValor().subtract(pago.getOrDefault(parcela.getId(), Dinheiro.ZERO));
	}

	static ContaResumo resumo(ContaCrediario conta, Map<Long, BigDecimal> pago, LocalDate hoje) {
		List<ParcelaResumo> lista = conta.getParcelas().stream().map(p -> resumo(p, pago, hoje)).toList();
		BigDecimal saldo = conta.estaCancelada() ? Dinheiro.ZERO
				: Dinheiro.somar(lista.stream().map(ParcelaResumo::saldo).toList());
		String situacao = conta.estaCancelada() ? "CANCELADA" : saldo.signum() == 0 ? "QUITADA" : "ABERTA";
		return new ContaResumo(conta.getId(), conta.getVendaId(), conta.getClienteId(), conta.getCriadaEm(),
				conta.getOrigem().name(), conta.getDataDaCompra(), conta.getDescricao(), conta.getValorTotal(),
				conta.getIntervaloDias(), situacao, saldo, lista);
	}

	static ParcelaResumo resumo(Parcela p, Map<Long, BigDecimal> pago, LocalDate hoje) {
		BigDecimal valorPago = pago.getOrDefault(p.getId(), Dinheiro.ZERO);
		BigDecimal saldo = p.getValor().subtract(valorPago);
		SituacaoDaParcela situacao;
		if (p.getConta().estaCancelada()) {
			situacao = SituacaoDaParcela.CANCELADA;
			saldo = Dinheiro.ZERO;
		} else if (saldo.signum() == 0) {
			situacao = SituacaoDaParcela.PAGA;
		} else if (p.getVencimento().isBefore(hoje)) {
			situacao = SituacaoDaParcela.VENCIDA;
		} else if (p.getVencimento().isEqual(hoje)) {
			situacao = SituacaoDaParcela.VENCE_HOJE;
		} else {
			situacao = SituacaoDaParcela.A_VENCER;
		}
		long atraso = situacao == SituacaoDaParcela.VENCIDA ? ChronoUnit.DAYS.between(p.getVencimento(), hoje) : 0;
		return new ParcelaResumo(p.getId(), p.getNumero(), p.getVencimento(), p.getValor(), valorPago, saldo, situacao,
				atraso);
	}

	static RecebimentoResumo resumo(RecebimentoCrediario r, Map<Long, Parcela> parcelasPorId,
			EstornoRecebimento estorno, BigDecimal saldoDevedor) {
		List<AbatimentoResumo> abatimentos = r.getAbatimentos().stream().map(a -> {
			Parcela p = parcelasPorId.get(a.getParcelaId());
			return new AbatimentoResumo(a.getParcelaId(), p.getConta().getId(), p.getNumero(), p.getVencimento(),
					a.getValor());
		}).toList();
		return new RecebimentoResumo(r.getId(), r.getClienteId(), r.getRecebidoEm(), r.getRecebidoPor(), r.getValor(),
				r.getForma(), r.getDinheiroRecebido(), r.getTroco(), r.getObservacao(), abatimentos,
				estorno == null ? null : estorno.getEstornadoEm(), estorno == null ? null : estorno.getEstornadoPor(),
				estorno == null ? null : estorno.getMotivo(), saldoDevedor);
	}

}
