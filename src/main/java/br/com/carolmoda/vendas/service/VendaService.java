package br.com.carolmoda.vendas.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.seguranca.service.UsuarioAtual;
import br.com.carolmoda.shared.exception.RecursoNaoEncontradoException;
import br.com.carolmoda.shared.exception.RegraDeNegocioException;
import br.com.carolmoda.shared.util.Datas;
import br.com.carolmoda.shared.util.Dinheiro;
import br.com.carolmoda.shared.util.Texto;
import br.com.carolmoda.vendas.dto.DevolucaoResumo;
import br.com.carolmoda.vendas.dto.NovaVenda;
import br.com.carolmoda.vendas.model.Devolucao;
import br.com.carolmoda.vendas.model.Pagamento;
import br.com.carolmoda.vendas.model.Venda;
import br.com.carolmoda.vendas.repository.DevolucaoRepository;
import br.com.carolmoda.vendas.repository.VendaRepository;
import lombok.RequiredArgsConstructor;

/**
 * Regras da venda e da devolução (RF11–RF15, fase 1). Service de domínio: só fala com os próprios repositórios.
 * Caixa, crediário, crédito e cadastro entram pelos casos de uso ({@code RegistrarVenda}, {@code CancelarVenda},
 * {@code DevolverVenda}); as telas de leitura ficam em {@link ConsultaDeVendas}.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class VendaService {

	private final VendaRepository vendas;
	private final DevolucaoRepository devolucoes;
	private final UsuarioAtual usuarioAtual;

	private final Clock relogio;

	/** As formas de pagamento da venda, com os valores normalizados. */
	public List<Pagamento> pagamentos(NovaVenda nova) {
		return nova.pagamentos().stream()
				.map(p -> new Pagamento(p.forma(), Dinheiro.normalizar(p.valor()), p.parcelasNoCartao()))
				.toList();
	}

	/**
	 * Monta a venda sem gravar e confere as regras dela: a soma dos pagamentos, o troco e, se parte for no crediário,
	 * que as parcelas foram informadas (e só nesse caso).
	 */
	public Venda montar(Long sessaoId, NovaVenda nova, List<Pagamento> pagamentos) {
		Venda venda = new Venda(sessaoId, Dinheiro.normalizar(nova.valorTotal()), Texto.vazioComoNulo(nova.descricao()),
				nova.clienteId(), pagamentos, Dinheiro.normalizar(nova.dinheiroRecebido()), usuarioAtual.obter().id(), LocalDateTime.now(relogio));
		BigDecimal aPrazo = venda.valorNoCrediario();
		if (aPrazo.signum() > 0 && nova.crediario() == null) {
			throw new RegraDeNegocioException("Informe em quantas parcelas fica a parte do crediário.");
		}
		if (aPrazo.signum() == 0 && nova.crediario() != null) {
			throw new RegraDeNegocioException("Parcelas só valem quando parte da venda é paga no crediário.");
		}
		return venda;
	}

	public Venda gravar(Venda venda) {
		return vendas.save(venda);
	}

	@Transactional(readOnly = true)
	public Venda buscar(Long id) {
		return vendas.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Venda não encontrada."));
	}

	/** A venda travada até o fim da transação, para cancelar ou devolver sem outra operação no meio. */
	public Venda travar(Long id) {
		return vendas.travar(id).orElseThrow(() -> new RecursoNaoEncontradoException("Venda não encontrada."));
	}

	/** Venda cancelada não cancela de novo, e venda com devolução só se corrige com outra devolução. */
	@Transactional(readOnly = true)
	public void exigirCancelavel(Venda venda) {
		if (venda.estaCancelada()) {
			throw new RegraDeNegocioException("Esta venda já foi cancelada.");
		}
		if (!devolucoes.findByVendaIdOrderByRegistradaEmAscIdAsc(venda.getId()).isEmpty()) {
			throw new RegraDeNegocioException("Esta venda já tem devolução e não pode mais ser cancelada.");
		}
	}

	public void cancelar(Venda venda, String motivo) {
		venda.cancelar(usuarioAtual.obter().id(), motivo.strip(), LocalDateTime.now(relogio));
	}

	/**
	 * Confere se a venda ainda pode ser devolvida (RF15, RN22): não cancelada, dentro do prazo de troca e sem passar
	 * do que falta devolver. Devolve o valor normalizado.
	 */
	@Transactional(readOnly = true)
	public BigDecimal conferirDevolucao(Venda venda, BigDecimal valorPedido, int prazoTrocaDias) {
		if (venda.estaCancelada()) {
			throw new RegraDeNegocioException("Esta venda foi cancelada; não há o que devolver.");
		}
		LocalDate dataDaCompra = venda.getRegistradaEm().toLocalDate();
		if (ChronoUnit.DAYS.between(dataDaCompra, LocalDate.now(relogio)) > prazoTrocaDias) {
			throw new RegraDeNegocioException("Esta venda é de %s e já passou o prazo de troca de %d %s."
					.formatted(Datas.formatar(dataDaCompra), prazoTrocaDias, prazoTrocaDias == 1 ? "dia" : "dias"));
		}
		BigDecimal valor = Dinheiro.normalizar(valorPedido);
		BigDecimal jaDevolvido = Dinheiro.somar(devolucoes.findByVendaIdOrderByRegistradaEmAscIdAsc(venda.getId()).stream()
				.map(Devolucao::getValor).toList());
		BigDecimal resta = venda.getValorTotal().subtract(jaDevolvido);
		if (valor.compareTo(resta) > 0) {
			throw new RegraDeNegocioException(jaDevolvido.signum() > 0
					? "Desta venda ainda dá para devolver %s (já foram devolvidos %s)."
							.formatted(Dinheiro.formatar(resta), Dinheiro.formatar(jaDevolvido))
					: "O valor é maior que o da venda (%s).".formatted(Dinheiro.formatar(venda.getValorTotal())));
		}
		return valor;
	}

	/** Venda com parte no crediário só devolve em crédito: ele pode abater as parcelas. */
	public void exigirDevolucaoEmDinheiroPermitida(Venda venda) {
		if (venda.valorNoCrediario().signum() > 0) {
			throw new RegraDeNegocioException(
					"Esta venda teve parte no crediário. Devolva em crédito: ele pode abater as parcelas.");
		}
	}

	public Devolucao devolverEmDinheiro(Long vendaId, BigDecimal valor, String motivo, Long sessaoId) {
		return devolucoes.save(Devolucao.emDinheiro(vendaId, valor, motivo.strip(), sessaoId, usuarioAtual.obter().id(), LocalDateTime.now(relogio)));
	}

	public Devolucao devolverEmCredito(Long vendaId, BigDecimal valor, String motivo, Long clienteId) {
		return devolucoes.save(Devolucao.emCredito(vendaId, valor, motivo.strip(), clienteId, usuarioAtual.obter().id(), LocalDateTime.now(relogio)));
	}

	public static DevolucaoResumo resumo(Devolucao d, BigDecimal saldoDeCredito) {
		return new DevolucaoResumo(d.getId(), d.getVendaId(), d.getValor(), d.getMotivo(), d.getDestino(), d.getClienteId(),
				d.getRegistradaEm(), d.getRegistradaPor(), saldoDeCredito);
	}

}
