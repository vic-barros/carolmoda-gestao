package br.com.carolmoda.crediario.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.caixa.dto.FormaDePagamento;
import br.com.carolmoda.caixa.service.CaixaService;
import br.com.carolmoda.crediario.dto.AbatimentoDoRecibo;
import br.com.carolmoda.crediario.dto.AbatimentoResumo;
import br.com.carolmoda.crediario.dto.ContaResumo;
import br.com.carolmoda.crediario.dto.ExtratoDaCliente;
import br.com.carolmoda.crediario.dto.MembroDaFamilia;
import br.com.carolmoda.crediario.dto.NovoRecebimento;
import br.com.carolmoda.crediario.dto.ParcelaEmAberto;
import br.com.carolmoda.crediario.dto.ParcelaResumo;
import br.com.carolmoda.crediario.dto.ParcelaSimulada;
import br.com.carolmoda.crediario.dto.PrazosDoCrediario;
import br.com.carolmoda.crediario.dto.RecebimentoResumo;
import br.com.carolmoda.crediario.dto.ReciboDePagamento;
import br.com.carolmoda.crediario.dto.SituacaoDaParcela;
import br.com.carolmoda.crediario.model.Abatimento;
import br.com.carolmoda.crediario.model.Cliente;
import br.com.carolmoda.crediario.model.ContaCrediario;
import br.com.carolmoda.crediario.model.EstornoRecebimento;
import br.com.carolmoda.crediario.model.Parcela;
import br.com.carolmoda.crediario.model.RecebimentoCrediario;
import br.com.carolmoda.crediario.repository.ClienteRepository;
import br.com.carolmoda.crediario.repository.ContaCrediarioRepository;
import br.com.carolmoda.crediario.repository.EstornoRecebimentoRepository;
import br.com.carolmoda.crediario.repository.ParcelaRepository;
import br.com.carolmoda.crediario.repository.RecebimentoCrediarioRepository;
import br.com.carolmoda.infra.dto.DadosDaLoja;
import br.com.carolmoda.infra.service.ConfiguracaoService;
import br.com.carolmoda.seguranca.service.UsuarioAtual;
import br.com.carolmoda.seguranca.service.UsuarioService;
import br.com.carolmoda.shared.exception.RecursoNaoEncontradoException;
import br.com.carolmoda.shared.exception.RegraDeNegocioException;
import br.com.carolmoda.shared.util.Datas;
import br.com.carolmoda.shared.util.Dinheiro;
import br.com.carolmoda.shared.util.Texto;
import br.com.carolmoda.shared.util.WhatsApp;
import lombok.RequiredArgsConstructor;

/**
 * Contas do crediário, parcelas e recebimentos (RF18–RF22, RF38, RN05, RN06, RN13, RN16, RN18).
 * <p>
 * O que já foi pago de cada parcela é sempre a soma dos abatimentos; nada é guardado como "saldo"
 * para não precisar ser atualizado.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class CrediarioService {

	private static final LocalDate INICIO_DOS_TEMPOS = LocalDate.of(2000, 1, 1);
	private static final LocalDate FIM_DOS_TEMPOS = LocalDate.of(2999, 12, 31);

	private static final Comparator<Parcela> MAIS_ANTIGA_PRIMEIRO = Comparator.comparing(Parcela::getVencimento)
			.thenComparing(p -> p.getConta().getDataDaCompra())
			.thenComparing(p -> p.getConta().getCriadaEm())
			.thenComparing(p -> p.getConta().getId())
			.thenComparingInt(Parcela::getNumero);

	private final ClienteRepository clientes;
	private final ContaCrediarioRepository contas;
	private final ParcelaRepository parcelas;
	private final RecebimentoCrediarioRepository recebimentos;
	private final EstornoRecebimentoRepository estornos;
	private final CaixaService caixa;
	private final UsuarioAtual usuarioAtual;
	private final UsuarioService usuarios;
	private final ConfiguracaoService configuracoes;
	private final CreditoService creditos;

	/** Garante que a cliente existe e está ativa, para ser vinculada a uma venda. */
	@Transactional(readOnly = true)
	public void exigirClienteAtiva(Long clienteId) {
		if (!buscarCliente(clienteId).isAtivo()) {
			throw new RegraDeNegocioException("Esta cliente está inativa. Reative o cadastro para vender para ela.");
		}
	}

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
	 * Abre a conta do crediário de uma venda (RF18). Chamado pelo módulo de vendas, na mesma transação
	 * da venda: se algo der errado aqui, a venda também não é gravada.
	 */
	public ContaResumo abrirConta(Long clienteId, Long vendaId, BigDecimal valor, PrazosDoCrediario prazos) {
		exigirClienteAtiva(clienteId);
		ContaCrediario conta = contas.save(novaConta(clienteId, vendaId, valor, prazos));
		return resumo(conta, Map.of(), LocalDate.now());
	}

	/** Contas de várias vendas de uma vez (lista de vendas do dia ou do período), pelo id da venda. */
	@Transactional(readOnly = true)
	public Map<Long, ContaResumo> contasDasVendas(Collection<Long> vendaIds) {
		if (vendaIds.isEmpty()) {
			return Map.of();
		}
		List<ContaCrediario> lista = contas.findByVendaIdIn(vendaIds);
		Map<Long, BigDecimal> pago = pagoPorParcela(lista.stream().flatMap(c -> c.getParcelas().stream()).toList());
		LocalDate hoje = LocalDate.now();
		return lista.stream().collect(Collectors.toMap(ContaCrediario::getVendaId, c -> resumo(c, pago, hoje)));
	}

	/** Cancela a conta junto com a venda. Não é possível depois que alguma parcela recebeu pagamento. */
	public void cancelarContaDaVenda(Long vendaId) {
		contas.findByVendaId(vendaId).ifPresent(conta -> {
			if (!pagoPorParcela(conta.getParcelas()).isEmpty()) {
				throw new RegraDeNegocioException(
						"Esta venda no crediário já tem parcela paga e não pode ser cancelada. Faça uma devolução.");
			}
			conta.cancelar(usuarioAtual.obter().id());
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
		return Dinheiro.somar(todas.stream().map(p -> saldo(p, pago)).toList());
	}

	/**
	 * Saldo devedor e parte vencida de cada cliente, sem o extrato completo (lista de clientes, fichas de família).
	 * Duas consultas para a lista toda: as contas abertas com as parcelas e o que já foi pago de cada parcela.
	 */
	@Transactional(readOnly = true)
	Map<Long, MembroDaFamilia> situacoes(Collection<Cliente> lista) {
		if (lista.isEmpty()) {
			return Map.of();
		}
		LocalDate hoje = LocalDate.now();
		Map<Long, List<Parcela>> porCliente = contas.findByClienteIdIn(lista.stream().map(Cliente::getId).toList()).stream()
				.filter(c -> !c.estaCancelada())
				.flatMap(c -> c.getParcelas().stream())
				.collect(Collectors.groupingBy(p -> p.getConta().getClienteId()));
		Map<Long, BigDecimal> pago = pagoPorParcela(porCliente.values().stream().flatMap(List::stream).toList());
		Map<Long, MembroDaFamilia> situacoes = new HashMap<>();
		for (Cliente cliente : lista) {
			List<Parcela> dela = porCliente.getOrDefault(cliente.getId(), List.of());
			BigDecimal saldo = Dinheiro.somar(dela.stream().map(p -> saldo(p, pago)).toList());
			BigDecimal vencido = Dinheiro.somar(dela.stream().filter(p -> p.getVencimento().isBefore(hoje))
					.map(p -> saldo(p, pago)).toList());
			situacoes.put(cliente.getId(), new MembroDaFamilia(ClienteService.resumo(cliente), saldo, vencido));
		}
		return situacoes;
	}

	/** Extrato da cliente: contas, parcelas, pagamentos e saldo devedor (RF21). */
	@Transactional(readOnly = true)
	public ExtratoDaCliente extrato(Long clienteId) {
		Cliente cliente = buscarCliente(clienteId);
		LocalDate hoje = LocalDate.now();
		List<ContaCrediario> lista = contas.findByClienteIdOrderByDataDaCompraAscCriadaEmAscIdAsc(clienteId);
		List<Parcela> todas = lista.stream().flatMap(c -> c.getParcelas().stream()).toList();
		Map<Long, BigDecimal> pago = pagoPorParcela(todas);

		List<ContaResumo> contasResumo = lista.stream().map(c -> resumo(c, pago, hoje)).toList();
		BigDecimal saldoDevedor = Dinheiro.somar(contasResumo.stream().map(ContaResumo::saldo).toList());
		BigDecimal totalVencido = Dinheiro.somar(contasResumo.stream().flatMap(c -> c.parcelas().stream())
				.filter(p -> p.situacao() == SituacaoDaParcela.VENCIDA).map(ParcelaResumo::saldo).toList());

		Map<Long, Parcela> porId = todas.stream().collect(Collectors.toMap(Parcela::getId, Function.identity()));
		List<RecebimentoCrediario> doCliente = recebimentos.findByClienteIdOrderByRecebidoEmAscIdAsc(clienteId);
		Map<Long, EstornoRecebimento> estornados = doCliente.isEmpty() ? Map.of()
				: estornos.findByRecebimentoIdIn(doCliente.stream().map(RecebimentoCrediario::getId).toList()).stream()
						.collect(Collectors.toMap(EstornoRecebimento::getRecebimentoId, Function.identity()));
		List<RecebimentoResumo> pagamentos = doCliente.stream()
				.map(r -> resumo(r, porId, estornados.get(r.getId()), null)).toList();

		return new ExtratoDaCliente(ClienteService.resumo(cliente), saldoDevedor, totalVencido, contasResumo, pagamentos);
	}

	/**
	 * Recebe um pagamento de crediário (RF19, RF20). O valor abate das parcelas mais antigas primeiro,
	 * a vencida mais antiga antes de todas (RN06), e pode ser parcial ou adiantado.
	 * Quando a cliente escolhe a compra que está pagando ({@code contaId}), abate só as parcelas dela.
	 */
	public RecebimentoResumo receber(Long clienteId, NovoRecebimento novo) {
		buscarCliente(clienteId);
		if (novo.forma() == FormaDePagamento.CREDITO_DA_CLIENTE) {
			creditos.conferirSaldo(clienteId, Dinheiro.normalizar(novo.valor()));
		}
		if (novo.forma() == FormaDePagamento.CREDIARIO) {
			throw new RegraDeNegocioException("Escolha como a cliente está pagando: dinheiro, cartão ou Pix.");
		}
		Long sessaoId = caixa.exigirSessaoAberta();
		BigDecimal valor = Dinheiro.normalizar(novo.valor());

		List<Parcela> abertas = new ArrayList<>(parcelasDasContasAbertas(clienteId));
		Map<Long, BigDecimal> pago = pagoPorParcela(abertas);
		abertas.removeIf(p -> saldo(p, pago).signum() == 0);
		abertas.sort(MAIS_ANTIGA_PRIMEIRO);
		BigDecimal saldoDevedor = Dinheiro.somar(abertas.stream().map(p -> saldo(p, pago)).toList());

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
			BigDecimal faltaNaCompra = Dinheiro.somar(aAbater.stream().map(p -> saldo(p, pago)).toList());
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
			BigDecimal parte = restante.min(saldo(parcela, pago));
			abatimentos.add(new Abatimento(parcela.getId(), parte));
			restante = restante.subtract(parte);
		}

		RecebimentoCrediario recebimento = recebimentos.save(new RecebimentoCrediario(clienteId, sessaoId, valor,
				novo.forma(), dinheiroRecebido, troco, Texto.vazioComoNulo(novo.observacao()), abatimentos,
				usuarioAtual.obter().id()));
		if (novo.forma() == FormaDePagamento.CREDITO_DA_CLIENTE) {
			creditos.usarEmPagamento(clienteId, recebimento.getId(), valor);
		}
		Map<Long, Parcela> porId = abertas.stream().collect(Collectors.toMap(Parcela::getId, Function.identity()));
		return resumo(recebimento, porId, null, saldoDevedor.subtract(valor));
	}

	/**
	 * Estorna um recebimento lançado errado. O recebimento não é apagado: passa a não abater nada, e o valor
	 * sai do caixa aberto agora, mesmo que o recebimento seja de um dia já fechado (RN10). Para corrigir,
	 * estorne e lance o recebimento certo.
	 */
	public RecebimentoResumo estornar(Long recebimentoId, String motivo) {
		RecebimentoCrediario recebimento = recebimentos.findById(recebimentoId)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Recebimento não encontrado."));
		if (estornos.existsByRecebimentoId(recebimentoId)) {
			throw new RegraDeNegocioException("Este recebimento já foi estornado.");
		}
		Long sessaoId = caixa.exigirSessaoAberta();
		if (recebimento.getForma() == FormaDePagamento.DINHEIRO) {
			BigDecimal naGaveta = caixa.dinheiroEsperadoNaGaveta(sessaoId);
			if (recebimento.getValor().compareTo(naGaveta) > 0) {
				throw new RegraDeNegocioException(("Não há dinheiro suficiente na gaveta para estornar %s "
						+ "(esperado na gaveta: %s). Registre um suprimento antes.")
						.formatted(Dinheiro.formatar(recebimento.getValor()), Dinheiro.formatar(naGaveta)));
			}
		}
		EstornoRecebimento estorno = estornos.save(
				new EstornoRecebimento(recebimentoId, sessaoId, motivo.strip(), usuarioAtual.obter().id()));
		if (recebimento.getForma() == FormaDePagamento.CREDITO_DA_CLIENTE) {
			creditos.devolverDoPagamentoEstornado(recebimentoId);
		}

		List<Parcela> todas = contas.findByClienteIdOrderByDataDaCompraAscCriadaEmAscIdAsc(recebimento.getClienteId()).stream()
				.flatMap(c -> c.getParcelas().stream()).toList();
		Map<Long, Parcela> porId = todas.stream().collect(Collectors.toMap(Parcela::getId, Function.identity()));
		return resumo(recebimento, porId, estorno, saldoDevedor(recebimento.getClienteId()));
	}

	/**
	 * Recibo de um pagamento (RF23), para imprimir ou mandar pelo WhatsApp. Pode ser reimpresso a qualquer hora;
	 * o saldo e o próximo vencimento são os do dia da emissão.
	 */
	@Transactional(readOnly = true)
	public ReciboDePagamento recibo(Long recebimentoId) {
		RecebimentoCrediario r = recebimentos.findById(recebimentoId)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Recebimento não encontrado."));
		Cliente cliente = buscarCliente(r.getClienteId());
		LocalDate hoje = LocalDate.now();
		List<ContaCrediario> doCliente = contas.findByClienteIdOrderByDataDaCompraAscCriadaEmAscIdAsc(cliente.getId());
		Map<Long, Parcela> porId = doCliente.stream().flatMap(c -> c.getParcelas().stream())
				.collect(Collectors.toMap(Parcela::getId, Function.identity()));
		List<AbatimentoDoRecibo> abatimentos = r.getAbatimentos().stream().map(a -> {
			Parcela p = porId.get(a.getParcelaId());
			return new AbatimentoDoRecibo(p.getNumero(), p.getConta().getNumeroParcelas(),
					p.getConta().getDataDaCompra(), p.getVencimento(), a.getValor());
		}).toList();

		List<Parcela> abertas = new ArrayList<>(parcelasDasContasAbertas(cliente.getId()));
		Map<Long, BigDecimal> pago = pagoPorParcela(abertas);
		abertas.removeIf(p -> saldo(p, pago).signum() == 0);
		abertas.sort(MAIS_ANTIGA_PRIMEIRO);
		BigDecimal saldoDevedor = Dinheiro.somar(abertas.stream().map(p -> saldo(p, pago)).toList());
		Parcela proxima = abertas.isEmpty() ? null : abertas.getFirst();
		boolean estornado = estornos.existsByRecebimentoId(recebimentoId);
		DadosDaLoja loja = configuracoes.dadosDaLoja();

		String texto = textoDoRecibo(loja, cliente.getNome(), r, abatimentos, hoje, saldoDevedor, proxima,
				proxima == null ? null : saldo(proxima, pago), estornado);
		return new ReciboDePagamento(loja, r.getId(), r.getRecebidoEm(), usuarios.nome(r.getRecebidoPor()),
				cliente.getId(), cliente.getNome(), r.getValor(), r.getForma(), r.getDinheiroRecebido(), r.getTroco(), abatimentos, hoje,
				saldoDevedor, proxima == null ? null : proxima.getVencimento(),
				proxima == null ? null : saldo(proxima, pago), estornado, texto, WhatsApp.link(cliente.getTelefone(), texto));
	}

	private static String textoDoRecibo(DadosDaLoja loja, String cliente, RecebimentoCrediario r,
			List<AbatimentoDoRecibo> abatimentos, LocalDate hoje, BigDecimal saldo, Parcela proxima,
			BigDecimal valorProxima, boolean estornado) {
		StringBuilder t = new StringBuilder();
		t.append('*').append(loja.nomeDaLoja()).append("* · recibo de pagamento\n");
		if (estornado) {
			t.append("PAGAMENTO ESTORNADO\n");
		}
		t.append(cliente).append(", recebemos ").append(Dinheiro.formatar(r.getValor())).append(" em ")
				.append(Datas.formatar(r.getRecebidoEm())).append(" (").append(r.getForma().descricao()).append(").\n");
		t.append("Abateu:\n");
		abatimentos.forEach(a -> t.append(a.numero()).append('/').append(a.totalDeParcelas()).append(" da compra de ")
				.append(Datas.formatar(a.dataDaCompra())).append(": ").append(Dinheiro.formatar(a.valor())).append('\n'));
		t.append("Saldo em ").append(Datas.formatar(hoje)).append(": ").append(Dinheiro.formatar(saldo)).append('\n');
		if (proxima != null) {
			t.append("Próximo vencimento: ").append(Datas.formatar(proxima.getVencimento())).append(", ")
					.append(Dinheiro.formatar(valorProxima)).append('\n');
		}
		t.append("Obrigada!");
		return t.toString();
	}

	/**
	 * Parcelas não pagas, com vencimento no período (RF22). Sem período, todas. A situação filtra
	 * vencidas, as que vencem hoje ou as que estão a vencer.
	 */
	@Transactional(readOnly = true)
	public List<ParcelaEmAberto> parcelasEmAberto(LocalDate de, LocalDate ate, Long clienteId,
			SituacaoDaParcela situacao) {
		LocalDate hoje = LocalDate.now();
		List<Parcela> doPeriodo = parcelas.doPeriodo(de != null ? de : INICIO_DOS_TEMPOS,
				ate != null ? ate : FIM_DOS_TEMPOS, clienteId, ContaCrediario.Situacao.ABERTA);
		Map<Long, BigDecimal> pago = pagoPorParcela(doPeriodo);
		Map<Long, Cliente> donas = clientes.findAllById(doPeriodo.stream().map(p -> p.getConta().getClienteId())
				.distinct().toList()).stream().collect(Collectors.toMap(Cliente::getId, Function.identity()));

		return doPeriodo.stream()
				.map(p -> {
					ParcelaResumo r = resumo(p, pago, hoje);
					Cliente c = donas.get(p.getConta().getClienteId());
					return new ParcelaEmAberto(p.getId(), p.getConta().getId(), c.getId(), c.getNome(), c.getTelefone(),
							p.getNumero(), p.getConta().getNumeroParcelas(), p.getVencimento(), p.getValor(), r.saldo(),
							r.situacao(), r.diasDeAtraso());
				})
				.filter(p -> p.situacao() != SituacaoDaParcela.PAGA)
				.filter(p -> situacao == null || p.situacao() == situacao)
				.toList();
	}

	private ContaCrediario novaConta(Long clienteId, Long vendaId, BigDecimal valor, PrazosDoCrediario prazos) {
		LocalDate hoje = LocalDate.now();
		Integer intervalo = prazos.intervaloDias();
		LocalDate primeiro = prazos.primeiroVencimento() != null ? prazos.primeiroVencimento()
				: ContaCrediario.primeiroVencimentoPadrao(hoje, intervalo);
		Long idUsuaria = clienteId == null ? null : usuarioAtual.obter().id();
		return new ContaCrediario(clienteId, vendaId, valor, prazos.parcelas(), primeiro, intervalo, hoje, idUsuaria);
	}

	private List<Parcela> parcelasDasContasAbertas(Long clienteId) {
		return contas.findByClienteIdOrderByDataDaCompraAscCriadaEmAscIdAsc(clienteId).stream()
				.filter(c -> !c.estaCancelada())
				.flatMap(c -> c.getParcelas().stream())
				.toList();
	}

	private Map<Long, BigDecimal> pagoPorParcela(List<Parcela> lista) {
		if (lista.isEmpty()) {
			return Map.of();
		}
		Map<Long, BigDecimal> pago = new HashMap<>();
		recebimentos.pagoPorParcela(lista.stream().map(Parcela::getId).toList())
				.forEach(p -> pago.put(p.getParcelaId(), p.getPago()));
		return pago;
	}

	private static BigDecimal saldo(Parcela parcela, Map<Long, BigDecimal> pago) {
		return parcela.getValor().subtract(pago.getOrDefault(parcela.getId(), Dinheiro.ZERO));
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

	private Cliente buscarCliente(Long id) {
		return clientes.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Cliente não encontrada."));
	}

	private static ContaResumo resumo(ContaCrediario conta, Map<Long, BigDecimal> pago, LocalDate hoje) {
		List<ParcelaResumo> lista = conta.getParcelas().stream().map(p -> resumo(p, pago, hoje)).toList();
		BigDecimal saldo = conta.estaCancelada() ? Dinheiro.ZERO
				: Dinheiro.somar(lista.stream().map(ParcelaResumo::saldo).toList());
		String situacao = conta.estaCancelada() ? "CANCELADA" : saldo.signum() == 0 ? "QUITADA" : "ABERTA";
		return new ContaResumo(conta.getId(), conta.getVendaId(), conta.getClienteId(), conta.getCriadaEm(),
				conta.getOrigem().name(), conta.getDataDaCompra(), conta.getDescricao(), conta.getValorTotal(), conta.getIntervaloDias(), situacao, saldo, lista);
	}

	private static ParcelaResumo resumo(Parcela p, Map<Long, BigDecimal> pago, LocalDate hoje) {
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

	private static RecebimentoResumo resumo(RecebimentoCrediario r, Map<Long, Parcela> parcelasPorId,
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
