package br.com.carolmoda.relatorios.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.caixa.dto.DestinoDoDinheiro;
import br.com.carolmoda.caixa.dto.FormaDePagamento;
import br.com.carolmoda.caixa.dto.SangriasESuprimentos;
import br.com.carolmoda.caixa.service.CaixaService;
import br.com.carolmoda.crediario.dto.ContasAReceber;
import br.com.carolmoda.crediario.dto.RecebidoPorForma;
import br.com.carolmoda.crediario.service.ConsultaDoCrediario;
import br.com.carolmoda.relatorios.dto.LinhaDoMovimento;
import br.com.carolmoda.relatorios.dto.MovimentoFinanceiro;
import br.com.carolmoda.relatorios.dto.RelatorioDeVendas;
import br.com.carolmoda.relatorios.dto.TotalNoDestino;
import br.com.carolmoda.relatorios.dto.VendasDaUsuaria;
import br.com.carolmoda.seguranca.service.UsuarioService;
import br.com.carolmoda.shared.exception.RegraDeNegocioException;
import br.com.carolmoda.shared.util.Dinheiro;
import br.com.carolmoda.vendas.dto.ResumoDeVendas;
import br.com.carolmoda.vendas.dto.TotalPorFormaDeVenda;
import br.com.carolmoda.vendas.service.ConsultaDeVendas;
import lombok.RequiredArgsConstructor;

/** Relatórios da tela Relatórios (RF31–RF33). Os períodos incluem os dois dias informados. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class RelatorioService {

	private static final long PERIODO_MAXIMO_DIAS = 366;

	private final ConsultaDeVendas vendas;
	private final ConsultaDoCrediario crediario;
	private final CaixaService caixa;
	private final UsuarioService usuarios;

	/** Vendas por período, forma de pagamento e vendedora (RF31). */
	public RelatorioDeVendas vendas(LocalDate de, LocalDate ate) {
		conferirPeriodo(de, ate);
		ResumoDeVendas resumo = vendas.resumo(de, ate);
		List<VendasDaUsuaria> porUsuaria = vendas.porUsuaria(de, ate).stream()
				.map(u -> new VendasDaUsuaria(u.idUsuaria(), usuarios.nome(u.idUsuaria()), u.quantidade(), u.total()))
				.sorted(Comparator.comparing(VendasDaUsuaria::total).reversed()).toList();
		return new RelatorioDeVendas(de, ate, resumo, Calculos.media(resumo.total(), resumo.quantidade()),
				DashboardService.ordenar(vendas.porForma(de, ate)), porUsuaria, vendas.porDia(de, ate));
	}

	/**
	 * Movimento financeiro (RF32): o que entrou (vendas, menos a parte a prazo, e pagamentos de crediário) e o que saiu
	 * (sangrias e estornos), com o saldo de cada destino do dinheiro.
	 */
	public MovimentoFinanceiro movimento(LocalDate de, LocalDate ate) {
		conferirPeriodo(de, ate);
		List<LinhaDoMovimento> entradas = new ArrayList<>();
		List<LinhaDoMovimento> saidas = new ArrayList<>();
		BigDecimal noCrediario = Dinheiro.ZERO;
		for (TotalPorFormaDeVenda f : DashboardService.ordenar(vendas.porForma(de, ate))) {
			if (f.forma() == FormaDePagamento.CREDIARIO) {
				noCrediario = f.valor();
			}
			else {
				entradas.add(linha("VENDA", "Vendas", f.forma(), f.quantidade(), f.valor()));
			}
		}
		for (RecebidoPorForma r : ordenarRecebido(crediario.entradasPorForma(de, ate))) {
			entradas.add(linha("RECEBIMENTO_CREDIARIO", "Pagamentos de crediário", r.forma(), r.quantidade(), r.valor()));
		}
		SangriasESuprimentos movs = caixa.sangriasESuprimentos(de, ate);
		if (movs.quantidadeDeSuprimentos() > 0) {
			entradas.add(new LinhaDoMovimento("SUPRIMENTO", "Suprimentos", null, DestinoDoDinheiro.GAVETA,
					movs.quantidadeDeSuprimentos(), movs.suprimentos()));
		}
		if (movs.quantidadeDeSangrias() > 0) {
			saidas.add(new LinhaDoMovimento("SANGRIA", "Sangrias", null, DestinoDoDinheiro.GAVETA,
					movs.quantidadeDeSangrias(), movs.sangrias()));
		}
		for (RecebidoPorForma e : ordenarRecebido(crediario.estornosPorForma(de, ate))) {
			saidas.add(linha("ESTORNO_DE_RECEBIMENTO", "Estornos de pagamento de crediário", e.forma(), e.quantidade(), e.valor()));
		}

		BigDecimal totalEntradas = Dinheiro.somar(entradas.stream().map(LinhaDoMovimento::valor).toList());
		BigDecimal totalSaidas = Dinheiro.somar(saidas.stream().map(LinhaDoMovimento::valor).toList());
		Map<DestinoDoDinheiro, BigDecimal[]> destinos = new EnumMap<>(DestinoDoDinheiro.class);
		for (DestinoDoDinheiro d : DestinoDoDinheiro.values()) {
			destinos.put(d, new BigDecimal[] { Dinheiro.ZERO, Dinheiro.ZERO });
		}
		entradas.forEach(l -> destinos.get(l.destino())[0] = destinos.get(l.destino())[0].add(l.valor()));
		saidas.forEach(l -> destinos.get(l.destino())[1] = destinos.get(l.destino())[1].add(l.valor()));
		List<TotalNoDestino> porDestino = destinos.entrySet().stream()
				.map(e -> new TotalNoDestino(e.getKey(), e.getValue()[0], e.getValue()[1], e.getValue()[0].subtract(e.getValue()[1])))
				.toList();
		return new MovimentoFinanceiro(de, ate, entradas, saidas, totalEntradas, totalSaidas,
				totalEntradas.subtract(totalSaidas), porDestino, noCrediario);
	}

	/** Contas a receber do crediário hoje (RF33). */
	public ContasAReceber contasAReceber() {
		return crediario.contasAReceber();
	}

	private static LinhaDoMovimento linha(String tipo, String descricao, FormaDePagamento forma, long quantidade,
			BigDecimal valor) {
		return new LinhaDoMovimento(tipo, descricao + " · " + forma.descricao(), forma, forma.destino(), quantidade, valor);
	}

	private static List<RecebidoPorForma> ordenarRecebido(List<RecebidoPorForma> lista) {
		return lista.stream().sorted(Comparator.comparing(RecebidoPorForma::forma)).toList();
	}

	private static void conferirPeriodo(LocalDate de, LocalDate ate) {
		if (ate.isBefore(de)) {
			throw new RegraDeNegocioException("A data final precisa ser igual ou depois da inicial.");
		}
		if (ChronoUnit.DAYS.between(de, ate) >= PERIODO_MAXIMO_DIAS) {
			throw new RegraDeNegocioException("Escolha um período de até um ano.");
		}
	}

}
