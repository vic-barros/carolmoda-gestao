package br.com.carolmoda.importacao.model;

import java.math.BigDecimal;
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
 * Uma planilha de fichas em papel que foi importada (RF37). Guarda o resumo e o hash do arquivo, para a mesma
 * planilha não entrar duas vezes. As contas criadas apontam para ela ({@code conta_crediario.importacao_id}).
 */
@Entity
@Table(name = "importacao")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Importacao {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 200, updatable = false)
	private String arquivo;

	@Column(name = "hash_arquivo", nullable = false, length = 64, updatable = false)
	private String hashArquivo;

	@Column(nullable = false, updatable = false)
	private int linhas;

	@Column(name = "clientes_novas", nullable = false, updatable = false)
	private int clientesNovas;

	@Column(name = "clientes_existentes", nullable = false, updatable = false)
	private int clientesExistentes;

	@Column(name = "familias_novas", nullable = false, updatable = false)
	private int familiasNovas;

	@Column(nullable = false, updatable = false)
	private int compras;

	@Column(name = "valor_total", nullable = false, precision = 12, scale = 2, updatable = false)
	private BigDecimal valorTotal;

	@Column(name = "importada_em", nullable = false, updatable = false)
	private LocalDateTime importadaEm;

	@Column(name = "importada_por", nullable = false, updatable = false)
	private Long importadaPor;

	public Importacao(String arquivo, String hashArquivo, int linhas, int clientesNovas, int clientesExistentes,
			int familiasNovas, int compras, BigDecimal valorTotal, Long idUsuaria,
			LocalDateTime agora) {
		this.arquivo = arquivo;
		this.hashArquivo = hashArquivo;
		this.linhas = linhas;
		this.clientesNovas = clientesNovas;
		this.clientesExistentes = clientesExistentes;
		this.familiasNovas = familiasNovas;
		this.compras = compras;
		this.valorTotal = valorTotal;
		this.importadaEm = agora;
		this.importadaPor = idUsuaria;
	}

}
