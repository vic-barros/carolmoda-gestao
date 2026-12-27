package br.com.carolmoda.crediario.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import br.com.carolmoda.shared.exception.RegraDeNegocioException;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Conta do crediário: a parte de uma venda que ficou a prazo, dividida em até 4 parcelas (RF18, RN05).
 * <p>
 * Os valores e vencimentos não mudam depois de criados. O que já foi pago vem dos abatimentos dos
 * recebimentos; por isso a conta só guarda se está aberta ou foi cancelada junto com a venda.
 */
@Entity
@Table(name = "conta_crediario")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ContaCrediario {

	public static final int MAXIMO_PARCELAS = 4;
	public static final int INTERVALO_MAXIMO_DIAS = 90;

	public enum Situacao {
		ABERTA, CANCELADA
	}

	/** De onde veio a conta: de uma venda lançada no sistema ou de uma ficha em papel importada (RF37). */
	public enum Origem {
		VENDA, PAPEL
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "cliente_id", nullable = false, updatable = false)
	private Long clienteId;

	/** {@code null} nas contas que vieram do papel. */
	@Column(name = "venda_id", updatable = false)
	private Long vendaId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10, updatable = false)
	private Origem origem;

	@Column(name = "data_da_compra", nullable = false, updatable = false)
	private LocalDate dataDaCompra;

	/** O que comprou, nas contas do papel. Nas de venda a descrição fica na venda. */
	@Column(length = 200, updatable = false)
	private String descricao;

	@Column(name = "importacao_id", updatable = false)
	private Long importacaoId;

	@Column(name = "valor_total", nullable = false, precision = 12, scale = 2, updatable = false)
	private BigDecimal valorTotal;

	@Column(name = "numero_parcelas", nullable = false, updatable = false)
	private int numeroParcelas;

	@Column(name = "primeiro_vencimento", nullable = false, updatable = false)
	private LocalDate primeiroVencimento;

	/** {@code null}: parcelas mensais, no mesmo dia dos meses seguintes (o padrão da loja). */
	@Column(name = "intervalo_dias", updatable = false)
	private Integer intervaloDias;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private Situacao situacao;

	@Column(name = "criada_em", nullable = false, updatable = false)
	private LocalDateTime criadaEm;

	@Column(name = "criada_por", nullable = false, updatable = false)
	private Long criadaPor;

	@Column(name = "cancelada_em")
	private LocalDateTime canceladaEm;

	@Column(name = "cancelada_por")
	private Long canceladaPor;

	@OneToMany(mappedBy = "conta", cascade = CascadeType.PERSIST)
	@OrderBy("numero")
	private List<Parcela> parcelas = new ArrayList<>();

	/**
	 * Cria a conta e gera as parcelas: valores iguais, com os centavos que sobram na primeira (RN18),
	 * e vencimentos a partir do primeiro (RF38): no mesmo dia dos meses seguintes, ou a cada
	 * {@code intervaloDias} quando ele é informado.
	 */
	public ContaCrediario(Long clienteId, Long vendaId, BigDecimal valorTotal, int numeroParcelas,
			LocalDate primeiroVencimento, Integer intervaloDias, Long idUsuaria, LocalDateTime agora) {
		LocalDate hoje = agora.toLocalDate();
		if (numeroParcelas < 1 || numeroParcelas > MAXIMO_PARCELAS) {
			throw new RegraDeNegocioException("O crediário pode ser de 1 a %d parcelas.".formatted(MAXIMO_PARCELAS));
		}
		if (intervaloDias != null && (intervaloDias < 1 || intervaloDias > INTERVALO_MAXIMO_DIAS)) {
			throw new RegraDeNegocioException(
					"O intervalo entre as parcelas precisa ser de 1 a %d dias.".formatted(INTERVALO_MAXIMO_DIAS));
		}
		if (!primeiroVencimento.isAfter(hoje)) {
			throw new RegraDeNegocioException("O primeiro vencimento precisa ser depois de hoje.");
		}
		this.clienteId = clienteId;
		this.vendaId = vendaId;
		this.origem = Origem.VENDA;
		this.dataDaCompra = hoje;
		this.valorTotal = valorTotal;
		this.numeroParcelas = numeroParcelas;
		this.primeiroVencimento = primeiroVencimento;
		this.intervaloDias = intervaloDias;
		this.situacao = Situacao.ABERTA;
		this.criadaEm = agora;
		this.criadaPor = idUsuaria;
		List<BigDecimal> valores = dividir(valorTotal, numeroParcelas);
		for (int i = 0; i < numeroParcelas; i++) {
			parcelas.add(new Parcela(this, i + 1, vencimento(primeiroVencimento, i, intervaloDias), valores.get(i)));
		}
	}

	/**
	 * Conta de uma ficha em papel (RF37): uma parcela só, com o que a cliente ainda deve. Ao contrário da
	 * venda, o vencimento pode já ter passado: a dívida antiga entra no sistema como vencida.
	 */
	public static ContaCrediario doPapel(Long clienteId, Long importacaoId, LocalDate dataDaCompra, String descricao,
			BigDecimal valorEmAberto, LocalDate vencimento, Long idUsuaria, LocalDateTime agora) {
		if (valorEmAberto.signum() <= 0) {
			throw new RegraDeNegocioException("O valor em aberto precisa ser maior que zero.");
		}
		if (vencimento.isBefore(dataDaCompra)) {
			throw new RegraDeNegocioException("O vencimento não pode ser antes da data da compra.");
		}
		ContaCrediario conta = new ContaCrediario();
		conta.clienteId = clienteId;
		conta.origem = Origem.PAPEL;
		conta.importacaoId = importacaoId;
		conta.dataDaCompra = dataDaCompra;
		conta.descricao = descricao;
		conta.valorTotal = valorEmAberto;
		conta.numeroParcelas = 1;
		conta.primeiroVencimento = vencimento;
		conta.situacao = Situacao.ABERTA;
		conta.criadaEm = agora;
		conta.criadaPor = idUsuaria;
		conta.parcelas.add(new Parcela(conta, 1, vencimento, valorEmAberto));
		return conta;
	}

	/**
	 * Vencimento da parcela {@code i} (0 é a primeira). Mensal: mesmo dia do primeiro vencimento nos meses
	 * seguintes; num mês sem esse dia, o último dia do mês (vencimento em 31/01 → 28/02 → 31/03).
	 */
	public static LocalDate vencimento(LocalDate primeiro, int i, Integer intervaloDias) {
		return intervaloDias == null ? primeiro.plusMonths(i) : primeiro.plusDays((long) i * intervaloDias);
	}

	/** Primeiro vencimento quando a venda não informa: um mês depois de hoje, ou o intervalo em dias. */
	public static LocalDate primeiroVencimentoPadrao(LocalDate hoje, Integer intervaloDias) {
		return intervaloDias == null ? hoje.plusMonths(1) : hoje.plusDays(intervaloDias);
	}

	/**
	 * Divide o valor em parcelas iguais; a diferença de centavos vai para a primeira (RN18).
	 * Ex.: R$ 100,00 em 3x = 33,34 + 33,33 + 33,33.
	 */
	public static List<BigDecimal> dividir(BigDecimal valor, int numeroParcelas) {
		BigDecimal parcela = valor.divide(BigDecimal.valueOf(numeroParcelas), 2, RoundingMode.DOWN);
		if (parcela.signum() <= 0) {
			throw new RegraDeNegocioException("O valor é pequeno demais para dividir em %d parcelas.".formatted(numeroParcelas));
		}
		BigDecimal primeira = valor.subtract(parcela.multiply(BigDecimal.valueOf(numeroParcelas - 1L)));
		List<BigDecimal> valores = new ArrayList<>();
		valores.add(primeira);
		for (int i = 1; i < numeroParcelas; i++) {
			valores.add(parcela);
		}
		return valores;
	}

	public boolean estaCancelada() {
		return situacao == Situacao.CANCELADA;
	}

	/** Cancela junto com a venda. Quem chama garante que nenhuma parcela foi paga. */
	public void cancelar(Long idUsuaria, LocalDateTime agora) {
		this.situacao = Situacao.CANCELADA;
		this.canceladaEm = agora;
		this.canceladaPor = idUsuaria;
	}

}
