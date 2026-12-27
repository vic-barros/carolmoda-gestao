package br.com.carolmoda.crediario.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Anulação de um recebimento lançado errado. Imutável, e no máximo um por recebimento.
 * O recebimento continua gravado; só deixa de contar nas parcelas, e o valor sai do caixa da sessão do estorno.
 */
@Entity
@Table(name = "estorno_recebimento")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EstornoRecebimento {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "recebimento_id", nullable = false, updatable = false)
	private Long recebimentoId;

	@Column(name = "sessao_caixa_id", nullable = false, updatable = false)
	private Long sessaoCaixaId;

	@Column(nullable = false, length = 200, updatable = false)
	private String motivo;

	@Column(name = "estornado_em", nullable = false, updatable = false)
	private LocalDateTime estornadoEm;

	@Column(name = "estornado_por", nullable = false, updatable = false)
	private Long estornadoPor;

	public EstornoRecebimento(Long recebimentoId, Long sessaoCaixaId, String motivo, Long idUsuaria,
			LocalDateTime agora) {
		this.recebimentoId = recebimentoId;
		this.sessaoCaixaId = sessaoCaixaId;
		this.motivo = motivo;
		this.estornadoEm = agora;
		this.estornadoPor = idUsuaria;
	}

}
