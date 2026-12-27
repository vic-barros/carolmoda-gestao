package br.com.carolmoda.vendas.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import org.hibernate.annotations.SQLOrder;

import br.com.carolmoda.caixa.dto.FormaDePagamento;
import br.com.carolmoda.shared.exception.RegraDeNegocioException;
import br.com.carolmoda.shared.util.Dinheiro;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Venda lançada no caixa. Na fase 1 não tem itens: só o valor total, as formas de pagamento e uma
 * descrição opcional ("2 blusas e 1 sandália"). A parte paga no crediário vira uma conta no módulo de crediário.
 * <p>
 * Uma venda nunca é editada. Se foi lançada errada, é cancelada (com motivo) e lançada de novo.
 */
@Entity
@Table(name = "venda")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Venda {

	public static final int MAXIMO_PARCELAS_CARTAO = 12;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "sessao_caixa_id", nullable = false, updatable = false)
	private Long sessaoCaixaId;

	@Column(name = "valor_total", nullable = false, precision = 12, scale = 2, updatable = false)
	private BigDecimal valorTotal;

	@Column(length = 200, updatable = false)
	private String descricao;

	@Column(name = "cliente_id", updatable = false)
	private Long clienteId;

	/** LAZY: carregada em lote ({@code default_batch_fetch_size}) quando a lista de vendas precisa dela. */
	@ElementCollection
	// na ordem em que foram lançados (o id da tabela é sequencial); sem isso o banco pode devolver em qualquer ordem
	@SQLOrder("id")
	@CollectionTable(name = "pagamento_venda", joinColumns = @JoinColumn(name = "venda_id"))
	private List<Pagamento> pagamentos = new ArrayList<>();

	@Column(name = "dinheiro_recebido", precision = 12, scale = 2, updatable = false)
	private BigDecimal dinheiroRecebido;

	@Column(nullable = false, precision = 12, scale = 2, updatable = false)
	private BigDecimal troco;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private SituacaoDaVenda situacao;

	@Column(name = "registrada_em", nullable = false, updatable = false)
	private LocalDateTime registradaEm;

	@Column(name = "registrada_por", nullable = false, updatable = false)
	private Long registradaPor;

	@Column(name = "cancelada_em")
	private LocalDateTime canceladaEm;

	@Column(name = "cancelada_por")
	private Long canceladaPor;

	@Column(name = "motivo_cancelamento", length = 200)
	private String motivoCancelamento;

	/**
	 * Registra a venda conferindo as regras de pagamento.
	 *
	 * @param valorTotal       valor da venda, com 2 casas
	 * @param pagamentos       uma entrada por forma de pagamento; a soma tem de ser o total (RN01)
	 * @param dinheiroRecebido quanto a cliente entregou em dinheiro, para calcular o troco (RF14);
	 *                         {@code null} quando ela deu o valor exato
	 */
	public Venda(Long sessaoCaixaId, BigDecimal valorTotal, String descricao, Long clienteId,
			List<Pagamento> pagamentos, BigDecimal dinheiroRecebido, Long idUsuaria,
			LocalDateTime agora) {
		if (pagamentos.isEmpty()) {
			throw new RegraDeNegocioException("Informe pelo menos uma forma de pagamento.");
		}
		conferirFormas(pagamentos);
		if (clienteId == null && pagamentos.stream().anyMatch(p -> p.getForma() == FormaDePagamento.CREDIARIO)) {
			throw new RegraDeNegocioException("Venda no crediário precisa de uma cliente cadastrada.");
		}
		if (clienteId == null && pagamentos.stream().anyMatch(p -> p.getForma() == FormaDePagamento.CREDITO_DA_CLIENTE)) {
			throw new RegraDeNegocioException("Para pagar com crédito, escolha a cliente da venda.");
		}
		conferirSoma(valorTotal, pagamentos);

		this.sessaoCaixaId = sessaoCaixaId;
		this.valorTotal = valorTotal;
		this.descricao = descricao;
		this.clienteId = clienteId;
		this.pagamentos.addAll(pagamentos);
		this.troco = calcularTroco(pagamentos, dinheiroRecebido);
		this.dinheiroRecebido = dinheiroRecebido;
		this.situacao = SituacaoDaVenda.CONCLUIDA;
		this.registradaEm = agora;
		this.registradaPor = idUsuaria;
	}

	/** Parte da venda paga com o crédito da cliente; zero quando não usou crédito. */
	public BigDecimal valorEmCreditoDaCliente() {
		return pagamentos.stream().filter(p -> p.getForma() == FormaDePagamento.CREDITO_DA_CLIENTE)
				.map(Pagamento::getValor).findFirst().orElse(BigDecimal.ZERO.setScale(2));
	}

	/** Parte da venda que ficou a prazo, no crediário; zero quando não houve crediário. */
	public BigDecimal valorNoCrediario() {
		return pagamentos.stream().filter(p -> p.getForma() == FormaDePagamento.CREDIARIO).map(Pagamento::getValor)
				.findFirst().orElse(Dinheiro.ZERO);
	}

	/** Parte da venda paga em dinheiro (sem o troco), que sai da gaveta se a venda for cancelada. */
	public BigDecimal valorEmDinheiro() {
		return pagamentos.stream().filter(p -> p.getForma() == FormaDePagamento.DINHEIRO).map(Pagamento::getValor)
				.findFirst().orElse(Dinheiro.ZERO);
	}

	public boolean estaCancelada() {
		return situacao == SituacaoDaVenda.CANCELADA;
	}

	public void cancelar(Long idUsuaria, String motivo, LocalDateTime agora) {
		if (estaCancelada()) {
			throw new RegraDeNegocioException("Esta venda já foi cancelada.");
		}
		this.situacao = SituacaoDaVenda.CANCELADA;
		this.canceladaEm = agora;
		this.canceladaPor = idUsuaria;
		this.motivoCancelamento = motivo;
	}

	private static void conferirFormas(List<Pagamento> pagamentos) {
		Set<FormaDePagamento> vistas = EnumSet.noneOf(FormaDePagamento.class);
		for (Pagamento pagamento : pagamentos) {
			if (!vistas.add(pagamento.getForma())) {
				throw new RegraDeNegocioException("Cada forma de pagamento só pode aparecer uma vez na venda.");
			}
			Integer parcelas = pagamento.getParcelasCartao();
			if (parcelas != null && pagamento.getForma() != FormaDePagamento.CREDITO) {
				throw new RegraDeNegocioException("Parcelas no cartão só valem para pagamento no crédito.");
			}
			if (parcelas != null && (parcelas < 1 || parcelas > MAXIMO_PARCELAS_CARTAO)) {
				throw new RegraDeNegocioException(
						"O crédito na maquineta pode ser de 1 a %d parcelas.".formatted(MAXIMO_PARCELAS_CARTAO));
			}
		}
	}

	private static void conferirSoma(BigDecimal valorTotal, List<Pagamento> pagamentos) {
		BigDecimal soma = Dinheiro.somar(pagamentos.stream().map(Pagamento::getValor).toList());
		if (soma.compareTo(valorTotal) != 0) {
			throw new RegraDeNegocioException("A soma dos pagamentos (%s) não bate com o total da venda (%s)."
					.formatted(Dinheiro.formatar(soma), Dinheiro.formatar(valorTotal)));
		}
	}

	private static BigDecimal calcularTroco(List<Pagamento> pagamentos, BigDecimal dinheiroRecebido) {
		BigDecimal emDinheiro = pagamentos.stream().filter(p -> p.getForma() == FormaDePagamento.DINHEIRO)
				.map(Pagamento::getValor).findFirst().orElse(null);
		if (dinheiroRecebido == null) {
			return Dinheiro.ZERO;
		}
		if (emDinheiro == null) {
			throw new RegraDeNegocioException("Dinheiro recebido só vale quando parte da venda é paga em dinheiro.");
		}
		if (dinheiroRecebido.compareTo(emDinheiro) < 0) {
			throw new RegraDeNegocioException("O dinheiro recebido (%s) é menor que a parte paga em dinheiro (%s)."
					.formatted(Dinheiro.formatar(dinheiroRecebido), Dinheiro.formatar(emDinheiro)));
		}
		return dinheiroRecebido.subtract(emDinheiro);
	}

}
