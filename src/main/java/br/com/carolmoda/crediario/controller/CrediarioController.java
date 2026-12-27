package br.com.carolmoda.crediario.controller;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.carolmoda.crediario.casodeuso.EstornarRecebimento;
import br.com.carolmoda.crediario.casodeuso.ReceberPagamento;
import br.com.carolmoda.crediario.dto.CreditoDaCliente;
import br.com.carolmoda.crediario.dto.EstornoDeRecebimento;
import br.com.carolmoda.crediario.dto.ExtratoDaCliente;
import br.com.carolmoda.crediario.dto.NovoRecebimento;
import br.com.carolmoda.crediario.dto.ParcelaEmAberto;
import br.com.carolmoda.crediario.dto.ParcelaSimulada;
import br.com.carolmoda.crediario.dto.PrazosDoCrediario;
import br.com.carolmoda.crediario.dto.RecebimentoResumo;
import br.com.carolmoda.crediario.dto.ReciboDePagamento;
import br.com.carolmoda.crediario.dto.SituacaoDaParcela;
import br.com.carolmoda.crediario.service.ConsultaDoCrediario;
import br.com.carolmoda.crediario.service.CrediarioService;
import br.com.carolmoda.shared.exception.RegraDeNegocioException;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/crediario")
@RequiredArgsConstructor
class CrediarioController {

	private final CrediarioService crediario;
	private final ConsultaDoCrediario consulta;
	private final ReceberPagamento receberPagamento;
	private final EstornarRecebimento estornarRecebimento;

	/** Extrato da cliente: contas, parcelas, pagamentos e saldo devedor (RF21). */
	@GetMapping("/clientes/{id}/extrato")
	ExtratoDaCliente extrato(@PathVariable Long id) {
		return consulta.extrato(id);
	}

	/** Pagamento de crediário: abate das parcelas mais antigas primeiro (RF19, RF20, RN06). */
	/** Crédito da cliente na loja (de devoluções): saldo e extrato. */
	@GetMapping("/clientes/{id}/credito")
	CreditoDaCliente credito(@PathVariable Long id) {
		return consulta.credito(id);
	}

	@PostMapping("/clientes/{id}/recebimentos")
	@ResponseStatus(HttpStatus.CREATED)
	RecebimentoResumo receber(@PathVariable Long id, @Valid @RequestBody NovoRecebimento recebimento) {
		return receberPagamento.executar(id, recebimento);
	}

	/** Recibo do pagamento (RF23): dados para a impressão e o texto para o WhatsApp. */
	@GetMapping("/recebimentos/{id}/recibo")
	ReciboDePagamento recibo(@PathVariable Long id) {
		return consulta.recibo(id);
	}

	/** Estorna um recebimento lançado errado: o valor volta para as parcelas e sai do caixa aberto. */
	@PostMapping("/recebimentos/{id}/estornar")
	RecebimentoResumo estornar(@PathVariable Long id, @Valid @RequestBody EstornoDeRecebimento estorno) {
		return estornarRecebimento.executar(id, estorno.motivo());
	}

	/**
	 * Parcelas não pagas (RF22). Filtros opcionais: período de vencimento, cliente e situação
	 * ({@code VENCIDA}, {@code VENCE_HOJE} ou {@code A_VENCER}).
	 */
	@GetMapping("/parcelas")
	List<ParcelaEmAberto> parcelas(
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
			@RequestParam(required = false) Long clienteId,
			@RequestParam(required = false) SituacaoDaParcela situacao) {
		if (situacao == SituacaoDaParcela.PAGA || situacao == SituacaoDaParcela.CANCELADA) {
			throw new RegraDeNegocioException("Filtre por VENCIDA, VENCE_HOJE ou A_VENCER.");
		}
		return consulta.parcelasEmAberto(de, ate, clienteId, situacao);
	}

	/** Prévia das parcelas antes de confirmar a venda (RN18, RF38). */
	@GetMapping("/simulacao")
	List<ParcelaSimulada> simular(@RequestParam BigDecimal valor, @RequestParam int parcelas,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate primeiroVencimento,
			@RequestParam(required = false) Integer intervaloDias) {
		if (valor.signum() <= 0 || valor.scale() > 2) {
			throw new RegraDeNegocioException("Informe um valor maior que zero, com no máximo 2 casas decimais.");
		}
		return crediario.simular(valor, new PrazosDoCrediario(parcelas, primeiroVencimento, intervaloDias));
	}

}
