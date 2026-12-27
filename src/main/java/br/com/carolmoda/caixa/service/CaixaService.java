package br.com.carolmoda.caixa.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.caixa.dto.CaixaFechado;
import br.com.carolmoda.caixa.dto.ConferenciaPorDestino;
import br.com.carolmoda.caixa.dto.DestinoDoDinheiro;
import br.com.carolmoda.caixa.dto.FechamentoDeCaixa;
import br.com.carolmoda.caixa.dto.FormaDePagamento;
import br.com.carolmoda.caixa.dto.LancamentoDoCaixa;
import br.com.carolmoda.caixa.dto.MovimentoDeCaixaResumo;
import br.com.carolmoda.caixa.dto.SangriaOuSuprimento;
import br.com.carolmoda.caixa.dto.SangriasESuprimentos;
import br.com.carolmoda.caixa.dto.SessaoDeCaixaResumo;
import br.com.carolmoda.caixa.dto.TipoDeLancamento;
import br.com.carolmoda.caixa.dto.TotalPorForma;
import br.com.carolmoda.caixa.model.ConferenciaCaixa;
import br.com.carolmoda.caixa.model.MovimentoCaixa;
import br.com.carolmoda.caixa.model.SessaoCaixa;
import br.com.carolmoda.caixa.model.TipoDeMovimento;
import br.com.carolmoda.caixa.repository.ConferenciaCaixaRepository;
import br.com.carolmoda.caixa.repository.MovimentoCaixaRepository;
import br.com.carolmoda.caixa.repository.SessaoCaixaRepository;
import br.com.carolmoda.seguranca.service.UsuarioAtual;
import br.com.carolmoda.shared.exception.RecursoNaoEncontradoException;
import br.com.carolmoda.shared.exception.RegraDeNegocioException;
import br.com.carolmoda.shared.util.Dinheiro;
import br.com.carolmoda.shared.util.Texto;
import lombok.RequiredArgsConstructor;

/**
 * Abertura do caixa, sangrias, suprimentos e fechamento por destino (RF25–RF29).
 * <p>
 * Os valores recebidos (vendas e, depois, crediário) chegam pelas {@link FonteDeLancamentos}.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class CaixaService {

	private final SessaoCaixaRepository sessoes;
	private final MovimentoCaixaRepository movimentos;
	private final ConferenciaCaixaRepository conferencias;
	private final List<FonteDeLancamentos> fontes;
	private final UsuarioAtual usuarioAtual;
	private final ApplicationEventPublisher eventos;

	private final Clock relogio;

	@Transactional(readOnly = true)
	public Optional<SessaoDeCaixaResumo> atual() {
		return sessoes.findBySituacao(SessaoCaixa.Situacao.ABERTA).map(this::resumo);
	}

	@Transactional(readOnly = true)
	public SessaoDeCaixaResumo obter(Long id) {
		return sessoes.findById(id).map(this::resumo)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Caixa não encontrado."));
	}

	/**
	 * Id da sessão aberta, para os outros módulos (vendas, crediário) vincularem seus lançamentos.
	 * Sem caixa aberto, nenhuma venda ou recebimento pode ser registrado. A sessão fica travada até
	 * o fim da transação de quem chamou, para o caixa não ser fechado no meio de uma venda.
	 */
	public Long exigirSessaoAberta() {
		return sessaoAbertaTravada().getId();
	}

	/**
	 * Trava a sessão aberta até o fim da transação de quem chamou, sem exigir que haja uma. É a primeira coisa que um
	 * caso de uso que mexe com dinheiro faz: assim duas operações (duas abas, o celular e o computador) nunca conferem
	 * saldo, crédito ou gaveta ao mesmo tempo; a segunda espera a primeira terminar e confere já com o resultado dela.
	 * Ordem das travas, para nunca haver impasse: sessão do caixa, depois a venda.
	 */
	public void travarSessaoAberta() {
		sessoes.travarPorSituacao(SessaoCaixa.Situacao.ABERTA);
	}

	/** Indica se a sessão ainda está aberta (ex.: uma venda só pode ser cancelada no caixa em que entrou). */
	@Transactional(readOnly = true)
	public boolean estaAberta(Long sessaoId) {
		return sessoes.findById(sessaoId).map(SessaoCaixa::estaAberta).orElse(false);
	}

	/** Dinheiro que deveria estar na gaveta agora, numa sessão aberta. */
	@Transactional(readOnly = true)
	public BigDecimal dinheiroEsperadoNaGaveta(Long sessaoId) {
		SessaoCaixa sessao = sessoes.findById(sessaoId)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Caixa não encontrado."));
		return apurar(sessao).esperadoPorDestino().get(DestinoDoDinheiro.GAVETA);
	}

	/** Cada sangria e suprimento de um período, na ordem em que foram feitos (exportação do movimento). */
	@Transactional(readOnly = true)
	public List<SangriaOuSuprimento> movimentosDoPeriodo(LocalDate de, LocalDate ate) {
		return movimentos.findByRegistradoEmGreaterThanEqualAndRegistradoEmLessThanOrderByRegistradoEmAscIdAsc(
				de.atStartOfDay(), ate.plusDays(1).atStartOfDay()).stream()
				.map(m -> new SangriaOuSuprimento(m.getRegistradoEm(), m.getTipo() == TipoDeMovimento.SANGRIA, m.getValor(),
						m.getMotivo(), m.getRegistradoPor()))
				.toList();
	}

	/** Sangrias e suprimentos de um período, para o movimento financeiro (RF32). Inclui os dois dias. */
	@Transactional(readOnly = true)
	public SangriasESuprimentos sangriasESuprimentos(LocalDate de, LocalDate ate) {
		long qtdSangrias = 0;
		long qtdSuprimentos = 0;
		BigDecimal sangrias = Dinheiro.ZERO;
		BigDecimal suprimentos = Dinheiro.ZERO;
		for (MovimentoCaixaRepository.PorTipo t : movimentos.totaisPorTipo(de.atStartOfDay(), ate.plusDays(1).atStartOfDay())) {
			if (TipoDeMovimento.SANGRIA.name().equals(t.getTipo())) {
				qtdSangrias = t.getQuantidade();
				sangrias = Dinheiro.normalizar(t.getValor());
			}
			else {
				qtdSuprimentos = t.getQuantidade();
				suprimentos = Dinheiro.normalizar(t.getValor());
			}
		}
		return new SangriasESuprimentos(qtdSangrias, sangrias, qtdSuprimentos, suprimentos);
	}

	public SessaoDeCaixaResumo abrir(BigDecimal trocoInicial) {
		if (sessoes.findBySituacao(SessaoCaixa.Situacao.ABERTA).isPresent()) {
			throw new RegraDeNegocioException("O caixa já está aberto.");
		}
		SessaoCaixa sessao = sessoes.save(new SessaoCaixa(Dinheiro.normalizar(trocoInicial), usuarioAtual.obter().id(), LocalDateTime.now(relogio)));
		return resumo(sessao);
	}

	public SessaoDeCaixaResumo registrar(TipoDeMovimento tipo, BigDecimal valor, String motivo) {
		SessaoCaixa sessao = sessaoAbertaTravada();
		BigDecimal valorNormalizado = Dinheiro.normalizar(valor);
		if (tipo == TipoDeMovimento.SANGRIA) {
			BigDecimal naGaveta = apurar(sessao).esperadoPorDestino().get(DestinoDoDinheiro.GAVETA);
			if (valorNormalizado.compareTo(naGaveta) > 0) {
				throw new RegraDeNegocioException("A sangria (%s) é maior que o dinheiro esperado na gaveta (%s)."
						.formatted(Dinheiro.formatar(valorNormalizado), Dinheiro.formatar(naGaveta)));
			}
		}
		movimentos.save(new MovimentoCaixa(sessao.getId(), tipo, valorNormalizado, motivo, usuarioAtual.obter().id(), LocalDateTime.now(relogio)));
		return resumo(sessao);
	}

	/**
	 * Fecha o caixa (RF29). A conferência é opcional por destino: o que vier em branco fecha com o valor calculado
	 * pelo sistema, sem conferência. O que for conferido é comparado com o esperado; diferenças são aceitas e
	 * ficam registradas, mas exigem uma explicação na observação.
	 */
	public SessaoDeCaixaResumo fechar(FechamentoDeCaixa conferido) {
		SessaoCaixa sessao = sessaoAbertaTravada();
		Map<DestinoDoDinheiro, BigDecimal> esperado = apurar(sessao).esperadoPorDestino();
		Map<DestinoDoDinheiro, BigDecimal> informado = new EnumMap<>(DestinoDoDinheiro.class);
		informado.put(DestinoDoDinheiro.GAVETA, normalizarOuNulo(conferido.dinheiroNaGaveta()));
		informado.put(DestinoDoDinheiro.MAQUINETA, normalizarOuNulo(conferido.maquineta()));
		informado.put(DestinoDoDinheiro.CONTA_CNPJ, normalizarOuNulo(conferido.contaCnpj()));

		List<ConferenciaCaixa> lista = new ArrayList<>();
		for (DestinoDoDinheiro destino : DestinoDoDinheiro.values()) {
			lista.add(new ConferenciaCaixa(sessao.getId(), destino, esperado.get(destino), informado.get(destino)));
		}
		String observacao = Texto.vazioComoNulo(conferido.observacao());
		if (observacao == null && lista.stream().anyMatch(c -> !c.bate())) {
			throw new RegraDeNegocioException(
					"O conferido não bate com o esperado. Explique a diferença na observação para fechar o caixa.");
		}

		conferencias.saveAll(lista);
		sessao.fechar(usuarioAtual.obter().id(), observacao, LocalDateTime.now(relogio));
		eventos.publishEvent(new CaixaFechado(sessao.getId(), sessao.getFechadaEm()));
		return resumo(sessao);
	}

	private static BigDecimal normalizarOuNulo(BigDecimal valor) {
		return valor == null ? null : Dinheiro.normalizar(valor);
	}

	private SessaoCaixa sessaoAbertaTravada() {
		return sessoes.travarPorSituacao(SessaoCaixa.Situacao.ABERTA)
				.orElseThrow(() -> new RegraDeNegocioException("O caixa está fechado. Abra o caixa para continuar."));
	}

	/** Tudo o que entrou e saiu numa sessão, já somado. */
	private record Apuracao(List<MovimentoCaixa> movimentos, BigDecimal suprimentos, BigDecimal sangrias,
			BigDecimal totalVendas, BigDecimal vendasNoCrediario, BigDecimal recebidoCrediario, BigDecimal devolvidoEmDinheiro,
			Map<FormaDePagamento, BigDecimal> vendasPorForma, Map<FormaDePagamento, BigDecimal> recebidoPorForma,
			Map<FormaDePagamento, BigDecimal> porForma, Map<DestinoDoDinheiro, BigDecimal> esperadoPorDestino) {
	}

	private Apuracao apurar(SessaoCaixa sessao) {
		List<MovimentoCaixa> lista = movimentos.findBySessaoIdOrderByRegistradoEmAscIdAsc(sessao.getId());
		BigDecimal suprimentos = somar(lista, TipoDeMovimento.SUPRIMENTO);
		BigDecimal sangrias = somar(lista, TipoDeMovimento.SANGRIA);

		List<LancamentoDoCaixa> lancamentos = fontes.stream()
				.flatMap(fonte -> fonte.lancamentosDaSessao(sessao.getId()).stream()).toList();
		BigDecimal totalVendas = Dinheiro.somar(lancamentos.stream()
				.filter(l -> l.tipo() == TipoDeLancamento.VENDA).map(LancamentoDoCaixa::valor).toList());
		BigDecimal vendasNoCrediario = Dinheiro.somar(lancamentos.stream()
				.filter(l -> l.tipo() == TipoDeLancamento.VENDA && l.forma() == FormaDePagamento.CREDIARIO)
				.map(LancamentoDoCaixa::valor).toList());
		BigDecimal recebidoCrediario = Dinheiro.somar(lancamentos.stream()
				.filter(l -> l.tipo() == TipoDeLancamento.RECEBIMENTO_CREDIARIO).map(LancamentoDoCaixa::valor).toList());
		BigDecimal devolvidoEmDinheiro = Dinheiro.somar(lancamentos.stream()
				.filter(l -> l.tipo() == TipoDeLancamento.DEVOLUCAO).map(LancamentoDoCaixa::valor).toList()).negate();

		Map<FormaDePagamento, BigDecimal> vendasPorForma = zeradoPorForma();
		Map<FormaDePagamento, BigDecimal> recebidoPorForma = zeradoPorForma();
		Map<FormaDePagamento, BigDecimal> porForma = zeradoPorForma();
		lancamentos.forEach(l -> {
			// a devolução em dinheiro desconta da coluna de vendas daquela forma
			var parcial = l.tipo() == TipoDeLancamento.RECEBIMENTO_CREDIARIO ? recebidoPorForma : vendasPorForma;
			parcial.merge(l.forma(), l.valor(), BigDecimal::add);
			porForma.merge(l.forma(), l.valor(), BigDecimal::add);
		});

		Map<DestinoDoDinheiro, BigDecimal> porDestino = new EnumMap<>(DestinoDoDinheiro.class);
		for (DestinoDoDinheiro destino : DestinoDoDinheiro.values()) {
			porDestino.put(destino, Dinheiro.ZERO);
		}
		porForma.forEach((forma, valor) -> {
			if (forma.entraNoCaixa()) {
				porDestino.merge(forma.destino(), valor, BigDecimal::add);
			}
		});
		porDestino.merge(DestinoDoDinheiro.GAVETA, sessao.getTrocoInicial().add(suprimentos).subtract(sangrias),
				BigDecimal::add);

		return new Apuracao(lista, suprimentos, sangrias, totalVendas, vendasNoCrediario, recebidoCrediario,
				devolvidoEmDinheiro, vendasPorForma, recebidoPorForma, porForma, porDestino);
	}

	private static Map<FormaDePagamento, BigDecimal> zeradoPorForma() {
		Map<FormaDePagamento, BigDecimal> mapa = new EnumMap<>(FormaDePagamento.class);
		for (FormaDePagamento forma : FormaDePagamento.values()) {
			mapa.put(forma, Dinheiro.ZERO);
		}
		return mapa;
	}

	private SessaoDeCaixaResumo resumo(SessaoCaixa sessao) {
		Apuracao apuracao = apurar(sessao);
		Map<DestinoDoDinheiro, ConferenciaCaixa> conferidos = new EnumMap<>(DestinoDoDinheiro.class);
		if (!sessao.estaAberta()) {
			conferencias.findBySessaoId(sessao.getId()).forEach(c -> conferidos.put(c.getDestino(), c));
		}

		List<TotalPorForma> totaisPorForma = apuracao.porForma().entrySet().stream()
				.map(e -> new TotalPorForma(e.getKey(), e.getKey().destino(), apuracao.vendasPorForma().get(e.getKey()),
						apuracao.recebidoPorForma().get(e.getKey()), e.getValue()))
				.toList();
		List<ConferenciaPorDestino> destinos = apuracao.esperadoPorDestino().entrySet().stream()
				.map(e -> conferencia(e.getKey(), e.getValue(), conferidos.get(e.getKey()))).toList();

		return new SessaoDeCaixaResumo(sessao.getId(), sessao.getSituacao().name(), sessao.getTrocoInicial(),
				sessao.getAbertaEm(), sessao.getAbertaPor(), sessao.getFechadaEm(), sessao.getFechadaPor(),
				apuracao.totalVendas(), apuracao.vendasNoCrediario(), apuracao.recebidoCrediario(),
				apuracao.devolvidoEmDinheiro(), apuracao.suprimentos(), apuracao.sangrias(),
				apuracao.esperadoPorDestino().get(DestinoDoDinheiro.GAVETA), totaisPorForma, destinos,
				sessao.getObservacaoFechamento(), apuracao.movimentos().stream().map(CaixaService::resumo).toList());
	}

	/** Depois do fechamento mostra o esperado gravado naquele momento, não um recalculado. */
	private static ConferenciaPorDestino conferencia(DestinoDoDinheiro destino, BigDecimal esperadoAgora,
			ConferenciaCaixa gravada) {
		if (gravada == null) {
			return new ConferenciaPorDestino(destino, esperadoAgora, null, null);
		}
		return new ConferenciaPorDestino(destino, gravada.getEsperado(), gravada.getConferido(), gravada.getDiferenca());
	}

	private static BigDecimal somar(List<MovimentoCaixa> lista, TipoDeMovimento tipo) {
		return Dinheiro.somar(lista.stream().filter(m -> m.getTipo() == tipo).map(MovimentoCaixa::getValor).toList());
	}

	private static MovimentoDeCaixaResumo resumo(MovimentoCaixa m) {
		return new MovimentoDeCaixaResumo(m.getId(), m.getTipo(), m.getValor(), m.getMotivo(), m.getRegistradoEm(),
				m.getRegistradoPor());
	}

}
