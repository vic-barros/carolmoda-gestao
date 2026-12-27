package br.com.carolmoda.crediario.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Pagamento de crediário feito por uma cliente (RF19, RF20). Imutável: guarda quanto foi para cada parcela.
 */
@Entity
@Table(name = "recebimento_crediario")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RecebimentoCrediario {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "cliente_id", nullable = false, updatable = false)
	private Long clienteId;

	@Column(name = "sessao_caixa_id", nullable = false, updatable = false)
	private Long sessaoCaixaId;

	@Column(nullable = false, precision = 12, scale = 2, updatable = false)
	private BigDecimal valor;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20, updatable = false)
	private FormaDePagamento forma;

	@Column(name = "dinheiro_recebido", precision = 12, scale = 2, updatable = false)
	private BigDecimal dinheiroRecebido;

	@Column(nullable = false, precision = 12, scale = 2, updatable = false)
	private BigDecimal troco;

	@Column(length = 200, updatable = false)
	private String observacao;

	@Column(name = "recebido_em", nullable = false, updatable = false)
	private LocalDateTime recebidoEm;

	@Column(name = "recebido_por", nullable = false, updatable = false)
	private Long recebidoPor;

	/** LAZY: carregada em lote ({@code default_batch_fetch_size}) quando a lista de recebimentos precisa dela. */
	@ElementCollection
	// na ordem em que foram lançados (o id da tabela é sequencial); sem isso o banco pode devolver em qualquer ordem
	@SQLOrder("id")
	@CollectionTable(name = "abatimento", joinColumns = @JoinColumn(name = "recebimento_id"))
	private List<Abatimento> abatimentos = new ArrayList<>();

	public RecebimentoCrediario(Long clienteId, Long sessaoCaixaId, BigDecimal valor, FormaDePagamento forma,
			BigDecimal dinheiroRecebido, BigDecimal troco, String observacao, List<Abatimento> abatimentos,
			Long idUsuaria, LocalDateTime agora) {
		this.clienteId = clienteId;
		this.sessaoCaixaId = sessaoCaixaId;
		this.valor = valor;
		this.forma = forma;
		this.dinheiroRecebido = dinheiroRecebido;
		this.troco = troco;
		this.observacao = observacao;
		this.abatimentos.addAll(abatimentos);
		this.recebidoEm = agora;
		this.recebidoPor = idUsuaria;
	}

}
