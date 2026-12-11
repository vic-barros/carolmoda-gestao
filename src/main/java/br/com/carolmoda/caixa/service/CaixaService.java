package br.com.carolmoda.caixa.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.caixa.dto.MovimentoDeCaixaResumo;
import br.com.carolmoda.caixa.dto.SessaoDeCaixaResumo;
import br.com.carolmoda.caixa.model.MovimentoCaixa;
import br.com.carolmoda.caixa.model.SessaoCaixa;
import br.com.carolmoda.caixa.model.TipoDeMovimento;
import br.com.carolmoda.caixa.repository.MovimentoCaixaRepository;
import br.com.carolmoda.caixa.repository.SessaoCaixaRepository;
import br.com.carolmoda.seguranca.service.UsuarioAtual;
import br.com.carolmoda.shared.exception.RegraDeNegocioException;
import lombok.RequiredArgsConstructor;

/**
 * Abertura do caixa, sangrias e suprimentos (RF25, RF26). O fechamento por destino (RF28, RF29)
 * entra junto com o lançamento de vendas.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class CaixaService {

	private final SessaoCaixaRepository sessoes;
	private final MovimentoCaixaRepository movimentos;
	private final UsuarioAtual usuarioAtual;

	@Transactional(readOnly = true)
	public Optional<SessaoDeCaixaResumo> atual() {
		return sessoes.findBySituacao(SessaoCaixa.Situacao.ABERTA).map(this::resumo);
	}

	/**
	 * Id da sessão aberta, para os outros módulos (vendas, crediário) vincularem seus lançamentos.
	 * Sem caixa aberto, nenhuma venda ou recebimento pode ser registrado.
	 */
	@Transactional(readOnly = true)
	public Long exigirSessaoAberta() {
		return sessaoAberta().getId();
	}

	public SessaoDeCaixaResumo abrir(BigDecimal trocoInicial) {
		if (sessoes.findBySituacao(SessaoCaixa.Situacao.ABERTA).isPresent()) {
			throw new RegraDeNegocioException("O caixa já está aberto.");
		}
		SessaoCaixa sessao = sessoes.save(new SessaoCaixa(trocoInicial, usuarioAtual.obter().id()));
		return resumo(sessao);
	}

	public SessaoDeCaixaResumo registrar(TipoDeMovimento tipo, BigDecimal valor, String motivo) {
		SessaoCaixa sessao = sessaoAberta();
		movimentos.save(new MovimentoCaixa(sessao.getId(), tipo, valor, motivo, usuarioAtual.obter().id()));
		return resumo(sessao);
	}

	private SessaoCaixa sessaoAberta() {
		return sessoes.findBySituacao(SessaoCaixa.Situacao.ABERTA)
				.orElseThrow(() -> new RegraDeNegocioException("O caixa está fechado. Abra o caixa para continuar."));
	}

	private SessaoDeCaixaResumo resumo(SessaoCaixa sessao) {
		List<MovimentoCaixa> lista = movimentos.findBySessaoIdOrderByRegistradoEmAscIdAsc(sessao.getId());
		BigDecimal suprimentos = somar(lista, TipoDeMovimento.SUPRIMENTO);
		BigDecimal sangrias = somar(lista, TipoDeMovimento.SANGRIA);
		BigDecimal esperado = sessao.getTrocoInicial().add(suprimentos).subtract(sangrias);
		return new SessaoDeCaixaResumo(sessao.getId(), sessao.getSituacao().name(), sessao.getTrocoInicial(),
				sessao.getAbertaEm(), sessao.getAbertaPor(), suprimentos, sangrias, esperado,
				lista.stream().map(CaixaService::resumo).toList());
	}

	private static BigDecimal somar(List<MovimentoCaixa> lista, TipoDeMovimento tipo) {
		return lista.stream().filter(m -> m.getTipo() == tipo).map(MovimentoCaixa::getValor)
				.reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
	}

	private static MovimentoDeCaixaResumo resumo(MovimentoCaixa m) {
		return new MovimentoDeCaixaResumo(m.getId(), m.getTipo(), m.getValor(), m.getMotivo(), m.getRegistradoEm(),
				m.getRegistradoPor());
	}

}
