package br.com.carolmoda.crediario.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.crediario.dto.CreditoDaCliente;
import br.com.carolmoda.crediario.dto.MovimentoDoCredito;
import br.com.carolmoda.crediario.model.MovimentoDeCredito;
import br.com.carolmoda.crediario.model.TipoDeCredito;
import br.com.carolmoda.crediario.repository.MovimentoDeCreditoRepository;
import br.com.carolmoda.seguranca.service.UsuarioAtual;
import br.com.carolmoda.shared.exception.RegraDeNegocioException;
import br.com.carolmoda.shared.util.Dinheiro;
import lombok.RequiredArgsConstructor;

/**
 * Crédito da cliente na loja (RF51, RN15). Nasce de uma devolução e é usado como forma de pagamento,
 * na venda ou nas parcelas do crediário. Não vence. Fica no cadastro da cliente (sem cartão impresso).
 */
@Service
@Transactional
@RequiredArgsConstructor
public class CreditoService {

	private final MovimentoDeCreditoRepository movimentos;
	private final UsuarioAtual usuarioAtual;

	private final Clock relogio;

	@Transactional(readOnly = true)
	public BigDecimal saldo(Long clienteId) {
		return Dinheiro.normalizar(movimentos.saldo(clienteId));
	}

	/** Saldo e movimentos do crédito. A cliente é conferida por quem chama ({@link ConsultaDoCrediario}). */
	@Transactional(readOnly = true)
	public CreditoDaCliente extrato(Long clienteId) {
		return new CreditoDaCliente(clienteId, saldo(clienteId),
				movimentos.findByClienteIdOrderByRegistradoEmDescIdDesc(clienteId).stream().map(CreditoService::resumo).toList());
	}

	/** A devolução de uma venda virou crédito para a cliente. */
	public BigDecimal creditarDevolucao(Long clienteId, BigDecimal valor, Long devolucaoId, Long vendaId) {
		movimentos.save(new MovimentoDeCredito(clienteId, TipoDeCredito.DEVOLUCAO, valor, devolucaoId, vendaId, null,
				usuarioAtual.obter().id(), LocalDateTime.now(relogio)));
		return saldo(clienteId);
	}

	/** Confere, antes de gravar a venda ou o pagamento, se a cliente tem crédito suficiente. */
	@Transactional(readOnly = true)
	public void conferirSaldo(Long clienteId, BigDecimal valor) {
		BigDecimal saldo = saldo(clienteId);
		if (valor.compareTo(saldo) > 0) {
			throw new RegraDeNegocioException(saldo.signum() == 0 ? "Esta cliente não tem crédito na loja."
					: "O crédito da cliente é de %s, menor que %s.".formatted(Dinheiro.formatar(saldo), Dinheiro.formatar(valor)));
		}
	}

	/** Usa o crédito para pagar parte de uma venda. */
	public void usarEmVenda(Long clienteId, Long vendaId, BigDecimal valor) {
		conferirSaldo(clienteId, valor);
		movimentos.save(new MovimentoDeCredito(clienteId, TipoDeCredito.USO_EM_VENDA, valor.negate(), null, vendaId, null,
				usuarioAtual.obter().id(), LocalDateTime.now(relogio)));
	}

	/** A venda que usou crédito foi cancelada: o que foi usado volta para a cliente. */
	public void devolverDaVendaCancelada(Long vendaId) {
		movimentos.findByVendaIdAndTipo(vendaId, TipoDeCredito.USO_EM_VENDA)
				.forEach(uso -> movimentos.save(new MovimentoDeCredito(uso.getClienteId(), TipoDeCredito.VENDA_CANCELADA,
						uso.getValor().negate(), null, vendaId, null, usuarioAtual.obter().id(), LocalDateTime.now(relogio))));
	}

	/** Usa o crédito para pagar parcelas do crediário. */
	public void usarEmPagamento(Long clienteId, Long recebimentoId, BigDecimal valor) {
		movimentos.save(new MovimentoDeCredito(clienteId, TipoDeCredito.USO_EM_PAGAMENTO, valor.negate(), null, null,
				recebimentoId, usuarioAtual.obter().id(), LocalDateTime.now(relogio)));
	}

	/** O pagamento feito com crédito foi estornado: o crédito volta para a cliente. */
	public void devolverDoPagamentoEstornado(Long recebimentoId) {
		movimentos.findByRecebimentoIdAndTipo(recebimentoId, TipoDeCredito.USO_EM_PAGAMENTO)
				.forEach(uso -> movimentos.save(new MovimentoDeCredito(uso.getClienteId(), TipoDeCredito.PAGAMENTO_ESTORNADO,
						uso.getValor().negate(), null, null, recebimentoId, usuarioAtual.obter().id(), LocalDateTime.now(relogio))));
	}

	private static MovimentoDoCredito resumo(MovimentoDeCredito m) {
		String descricao = switch (m.getTipo()) {
			case DEVOLUCAO -> "Devolução da venda nº " + m.getVendaId();
			case USO_EM_VENDA -> "Usado na venda nº " + m.getVendaId();
			case USO_EM_PAGAMENTO -> "Usado para pagar parcelas (recibo nº " + m.getRecebimentoId() + ")";
			case VENDA_CANCELADA -> "Voltou: venda nº " + m.getVendaId() + " cancelada";
			case PAGAMENTO_ESTORNADO -> "Voltou: pagamento do recibo nº " + m.getRecebimentoId() + " estornado";
		};
		return new MovimentoDoCredito(m.getId(), m.getRegistradoEm(), m.getTipo().name(), descricao, m.getValor(),
				m.getVendaId(), m.getRecebimentoId(), m.getRegistradoPor());
	}

}
