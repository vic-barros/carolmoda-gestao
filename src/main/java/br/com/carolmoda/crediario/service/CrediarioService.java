package br.com.carolmoda.crediario.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.caixa.dto.FormaDePagamento;
import br.com.carolmoda.crediario.dto.ContaResumo;
import br.com.carolmoda.crediario.dto.MembroDaFamilia;
import br.com.carolmoda.crediario.dto.NovoRecebimento;
import br.com.carolmoda.crediario.dto.ParcelaSimulada;
import br.com.carolmoda.crediario.dto.PrazosDoCrediario;
import br.com.carolmoda.crediario.dto.RecebimentoResumo;
import br.com.carolmoda.crediario.model.Abatimento;
import br.com.carolmoda.crediario.model.Cliente;
import br.com.carolmoda.crediario.model.ContaCrediario;
import br.com.carolmoda.crediario.model.EstornoRecebimento;
import br.com.carolmoda.crediario.model.Parcela;
import br.com.carolmoda.crediario.model.RecebimentoCrediario;
import br.com.carolmoda.crediario.repository.ContaCrediarioRepository;
import br.com.carolmoda.crediario.repository.EstornoRecebimentoRepository;
import br.com.carolmoda.crediario.repository.ParcelaRepository;
import br.com.carolmoda.crediario.repository.RecebimentoCrediarioRepository;
import br.com.carolmoda.seguranca.service.UsuarioAtual;
import br.com.carolmoda.shared.exception.RecursoNaoEncontradoException;
import br.com.carolmoda.shared.exception.RegraDeNegocioException;
import br.com.carolmoda.shared.util.Dinheiro;
import br.com.carolmoda.shared.util.Texto;
import lombok.RequiredArgsConstructor;

/**
 * Regras do crediário: contas, parcelas, recebimentos e estornos (RF18–RF20, RF38, RN05, RN06, RN13, RN16, RN18).
 * <p>
 * Service de domínio: só fala com os próprios repositórios. Caixa, crédito da cliente e cadastro entram pelos casos
 * de uso ({@code ReceberPagamento}, {@code EstornarRecebimento}, {@code RegistrarVenda}), que juntam as peças numa
 * transação. As telas de leitura (extrato, recibo, vencimentos) ficam em {@link ConsultaDoCrediario}.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class CrediarioService {

	private final ContaCrediarioRepository contas;
	private final ParcelaRepository parcelas;
	private final RecebimentoCrediarioRepository recebimentos;
	private final EstornoRecebimentoRepository estornos;
	private final UsuarioAtual usuarioAtual;

	private final Clock relogio;

	/** Confere parcelas, intervalo e primeiro vencimento sem gravar nada (antes de registrar a venda). */
	@Transactional(readOnly = true)
	public void conferirPrazos(BigDecimal valor, PrazosDoCrediario prazos) {
		novaConta(null, null, valor, prazos);
	}

	/** Prévia das parcelas, para a tela de venda mostrar antes de confirmar. */
	@Transactional(readOnly = true)
	public List<ParcelaSimulada> simular(BigDecimal valor, PrazosDoCrediario prazos) {
		ContaCrediario conta = novaConta(null, null, Dinheiro.normalizar(valor), prazos);
		return conta.getParcelas().stream()
				.map(p -> new ParcelaSimulada(p.getNumero(), p.getVencimento(), p.getValor())).toList();
	}

	/**
	 * Abre a conta do crediário de uma venda (RF18). Chamado pelo caso de uso da venda, na mesma transação:
	 * se algo der errado aqui, a venda também não é gravada. A cliente já foi conferida por ele.
	 */
	public ContaResumo abrirConta(Long clienteId, Long vendaId, BigDecimal valor, PrazosDoCrediario prazos) {
		ContaCrediario conta = contas.save(novaConta(clienteId, vendaId, valor, prazos));
		return ResumosDoCrediario.resumo(conta, Map.of(), LocalDate.now(relogio));
	}

	/** Contas de várias vendas de uma vez (lista de vendas do dia ou do período), pelo id da venda. */
	@Transactional(readOnly = true)
	public Map<Long, ContaResumo> contasDasVendas(Collection<Long> vendaIds) {
		if (vendaIds.isEmpty()) {
			return Map.of();
		}
		List<ContaCrediario> lista = contas.findByVendaIdIn(vendaIds);
		Map<Long, BigDecimal> pago = pagoPorParcela(lista.stream().flatMap(c -> c.getParcelas().stream()).toList());
		LocalDate hoje = LocalDate.now(relogio);
		return lista.stream().collect(Collectors.toMap(ContaCrediario::getVendaId,
				c -> ResumosDoCrediario.resumo(c, pago, hoje)));
	}

	/** Compras das fichas em papel já importadas para a cliente, para não importar a mesma duas vezes. */
	@Transactional(readOnly = true)
	public List<ContaCrediario> comprasDoPapel(Long clienteId) {
		return contas.findByClienteIdAndOrigem(clienteId, ContaCrediario.Origem.PAPEL);
	}

	/** Grava uma compra da ficha em papel como conta do crediário (RF37), já conferida pela importação. */
	public void importarCompraDoPapel(Long clienteId, Long importacaoId, LocalDate dataDaCompra, String descricao,
			BigDecimal valorEmAberto, LocalDate vencimento) {
		contas.save(ContaCrediario.doPapel(clienteId, importacaoId, dataDaCompra, descricao,
				Dinheiro.normalizar(valorEmAberto), vencimento, usuarioAtual.obter().id(), LocalDateTime.now(relogio)));
	}

	/** Cancela a conta junto com a venda. Não é possível depois que alguma parcela recebeu pagamento. */
	public void cancelarContaDaVenda(Long vendaId) {
		contas.findByVendaId(vendaId).ifPresent(conta -> {
			if (!pagoPorParcela(conta.getParcelas()).isEmpty()) {
				throw new RegraDeNegocioException(
						"Esta venda no crediário já tem parcela paga e não pode ser cancelada. Faça uma devolução.");
			}
			conta.cancelar(usuarioAtual.obter().id(), LocalDateTime.now(relogio));
		});
	}

	/** Garante que a parcela existe (ex.: antes de registrar um lembrete dela). */
	@Transactional(readOnly = true)
	public void exigirParcela(Long parcelaId) {
		if (!parcelas.existsById(parcelaId)) {
			throw new RecursoNaoEncontradoException("Parcela não encontrada.");
		}
	}

	@Transactional(readOnly = true)
	public BigDecimal saldoDevedor(Long clienteId) {
		List<Parcela> todas = parcelasDasContasAbertas(clienteId);
		Map<Long, BigDecimal> pago = pagoPorParcela(todas);
		return Dinheiro.somar(todas.stream().map(p -> ResumosDoCrediario.saldo(p, pago)).toList());
	}

	/**
	 * Saldo devedor e parte vencida de cada cliente, sem o extrato completo (lista de clientes, fichas de família).
	 * Duas consultas para a lista toda: as contas abertas com as parcelas e o que já foi pago de cada parcela.
	 */
	@Transactional(readOnly = true)
	public Map<Long, MembroDaFamilia> situacoes(Collection<Cliente> lista) {
		if (lista.isEmpty()) {
			return Map.of();
		}
		LocalDate hoje = LocalDate.now(relogio);
		Map<Long, List<Parcela>> porCliente = contas.findByClienteIdIn(lista.stream().map(Cliente::getId).toList()).stream()
				.filter(c -> !c.estaCancelada())
				.flatMap(c -> c.getParcelas().stream())
				.collect(Collectors.groupingBy(p -> p.getConta().getClienteId()));
		Map<Long, BigDecimal> pago = pagoPorParcela(porCliente.values().stream().flatMap(List::stream).toList());
		Map<Long, MembroDaFamilia> situacoes = new HashMap<>();
		for (Cliente cliente : lista) {
			List<Parcela> dela = porCliente.getOrDefault(cliente.getId(), List.of());
			BigDecimal saldo = Dinheiro.somar(dela.stream().map(p -> ResumosDoCrediario.saldo(p, pago)).toList());
			BigDecimal vencido = Dinheiro.somar(dela.stream().filter(p -> p.getVencimento().isBefore(hoje))
					.map(p -> ResumosDoCrediario.saldo(p, pago)).toList());
			situacoes.put(cliente.getId(), new MembroDaFamilia(ClienteService.resumo(cliente), saldo, vencido));
		}
		return situacoes;
	}

	/** O crediário não recebe pagamento "no crediário": a cliente paga em dinheiro, cartão, Pix ou crédito. */
	public void exigirFormaDeRecebimento(FormaDePagamento forma) {
		if (forma == FormaDePagamento.CREDIARIO) {
			throw new RegraDeNegocioException("Escolha como a cliente está pagando: dinheiro, cartão ou Pix.");
		}
	}

	/**
	 * Grava o pagamento abatendo das parcelas (RF19, RF20). O valor abate das parcelas mais antigas primeiro,
	 * a vencida mais antiga antes de todas (RN06), e pode ser parcial ou adiantado. Quando a cliente escolhe a compra
	 * que está pagando ({@code contaId}), abate só as parcelas dela. A cliente, o caixa aberto e o crédito são
	 * conferidos antes pelo caso de uso.
	 */
	public RecebimentoResumo receber(Long clienteId, Long sessaoId, NovoRecebimento novo) {
		BigDecimal valor = Dinheiro.normalizar(novo.valor());

		List<Parcela> abertas = new ArrayList<>(parcelasDasContasAbertas(clienteId));
		Map<Long, BigDecimal> pago = pagoPorParcela(abertas);
		abertas.removeIf(p -> ResumosDoCrediario.saldo(p, pago).signum() == 0);
		abertas.sort(ResumosDoCrediario.MAIS_ANTIGA_PRIMEIRO);
		BigDecimal saldoDevedor = Dinheiro.somar(abertas.stream().map(p -> ResumosDoCrediario.saldo(p, pago)).toList());

		if (saldoDevedor.signum() == 0) {
			throw new RegraDeNegocioException("Esta cliente não tem parcelas em aberto no crediário.");
		}
		List<Parcela> aAbater = abertas;
		if (novo.contaId() != null) {
			aAbater = abertas.stream().filter(p -> p.getConta().getId().equals(novo.contaId())).toList();
			if (aAbater.isEmpty()) {
				throw new RegraDeNegocioException(contas.findById(novo.contaId())
						.filter(c -> c.getClienteId().equals(clienteId))
						.map(c -> "Esta compra já está paga ou foi cancelada.")
						.orElse("Esta compra não é desta cliente."));
			}
			BigDecimal faltaNaCompra = Dinheiro.somar(aAbater.stream().map(p -> ResumosDoCrediario.saldo(p, pago)).toList());
			if (valor.compareTo(faltaNaCompra) > 0) {
				throw new RegraDeNegocioException("O valor (%s) é maior que o que falta pagar nesta compra (%s)."
						.formatted(Dinheiro.formatar(valor), Dinheiro.formatar(faltaNaCompra)));
			}
		} else if (valor.compareTo(saldoDevedor) > 0) {
			throw new RegraDeNegocioException("O valor (%s) é maior que o saldo devedor da cliente (%s)."
					.formatted(Dinheiro.formatar(valor), Dinheiro.formatar(saldoDevedor)));
		}
		BigDecimal dinheiroRecebido = Dinheiro.normalizar(novo.dinheiroRecebido());
		BigDecimal troco = calcularTroco(novo.forma(), valor, dinheiroRecebido);

		List<Abatimento> abatimentos = new ArrayList<>();
		BigDecimal restante = valor;
		for (Parcela parcela : aAbater) {
			if (restante.signum() == 0) {
				break;
			}
			BigDecimal parte = restante.min(ResumosDoCrediario.saldo(parcela, pago));
			abatimentos.add(new Abatimento(parcela.getId(), parte));
			restante = restante.subtract(parte);
		}

		RecebimentoCrediario recebimento = recebimentos.save(new RecebimentoCrediario(clienteId, sessaoId, valor,
				novo.forma(), dinheiroRecebido, troco, Texto.vazioComoNulo(novo.observacao()), abatimentos,
				usuarioAtual.obter().id(), LocalDateTime.now(relogio)));
		Map<Long, Parcela> porId = abertas.stream().collect(Collectors.toMap(Parcela::getId, Function.identity()));
		return ResumosDoCrediario.resumo(recebimento, porId, null, saldoDevedor.subtract(valor));
	}

	/** O recebimento, para estornar; recusa o que já foi estornado. */
	@Transactional(readOnly = true)
	public RecebimentoCrediario recebimentoParaEstornar(Long recebimentoId) {
		RecebimentoCrediario recebimento = recebimentos.findById(recebimentoId)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Recebimento não encontrado."));
		if (estornos.existsByRecebimentoId(recebimentoId)) {
			throw new RegraDeNegocioException("Este recebimento já foi estornado.");
		}
		return recebimento;
	}

	/**
	 * Grava o estorno. O recebimento não é apagado: passa a não abater nada, e o valor sai do caixa aberto agora
	 * (RN10). Quem confere o caixa e devolve o crédito é o caso de uso.
	 */
	public RecebimentoResumo estornar(RecebimentoCrediario recebimento, Long sessaoId, String motivo) {
		EstornoRecebimento estorno = estornos.save(
				new EstornoRecebimento(recebimento.getId(), sessaoId, motivo.strip(), usuarioAtual.obter().id(), LocalDateTime.now(relogio)));
		List<Parcela> todas = contas.findByClienteIdOrderByDataDaCompraAscCriadaEmAscIdAsc(recebimento.getClienteId()).stream()
				.flatMap(c -> c.getParcelas().stream()).toList();
		Map<Long, Parcela> porId = todas.stream().collect(Collectors.toMap(Parcela::getId, Function.identity()));
		return ResumosDoCrediario.resumo(recebimento, porId, estorno, saldoDevedor(recebimento.getClienteId()));
	}

	private ContaCrediario novaConta(Long clienteId, Long vendaId, BigDecimal valor, PrazosDoCrediario prazos) {
		LocalDateTime agora = LocalDateTime.now(relogio);
		LocalDate hoje = agora.toLocalDate();
		Integer intervalo = prazos.intervaloDias();
		LocalDate primeiro = prazos.primeiroVencimento() != null ? prazos.primeiroVencimento()
				: ContaCrediario.primeiroVencimentoPadrao(hoje, intervalo);
		Long idUsuaria = clienteId == null ? null : usuarioAtual.obter().id();
		return new ContaCrediario(clienteId, vendaId, valor, prazos.parcelas(), primeiro, intervalo, idUsuaria, agora);
	}

	private List<Parcela> parcelasDasContasAbertas(Long clienteId) {
		return contas.findByClienteIdOrderByDataDaCompraAscCriadaEmAscIdAsc(clienteId).stream()
				.filter(c -> !c.estaCancelada())
				.flatMap(c -> c.getParcelas().stream())
				.toList();
	}

	private Map<Long, BigDecimal> pagoPorParcela(List<Parcela> lista) {
		return ResumosDoCrediario.pagoPorParcela(recebimentos, lista);
	}

	private static BigDecimal calcularTroco(FormaDePagamento forma, BigDecimal valor, BigDecimal dinheiroRecebido) {
		if (dinheiroRecebido == null) {
			return Dinheiro.ZERO;
		}
		if (forma != FormaDePagamento.DINHEIRO) {
			throw new RegraDeNegocioException("Dinheiro recebido só vale para pagamento em dinheiro.");
		}
		if (dinheiroRecebido.compareTo(valor) < 0) {
			throw new RegraDeNegocioException("O dinheiro recebido (%s) é menor que o valor do pagamento (%s)."
					.formatted(Dinheiro.formatar(dinheiroRecebido), Dinheiro.formatar(valor)));
		}
		return dinheiroRecebido.subtract(valor);
	}

}
