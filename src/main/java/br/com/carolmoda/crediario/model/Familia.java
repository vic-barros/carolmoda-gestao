package br.com.carolmoda.crediario.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import br.com.carolmoda.shared.util.Texto;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Ficha de família no crediário: junta clientes da mesma família para ver o total que devem.
 * Cada cliente continua com a própria dívida; quem faz parte é guardado na cliente ({@code familia_id}).
 */
@Entity
@Table(name = "familia")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Familia {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	/** Lock otimista: muda a cada gravação; quem salva a partir de uma versão velha recebe 409. */
	@Version
	private long versao;

	@Column(nullable = false, length = 100)
	private String nome;

	@Column(name = "nome_busca", nullable = false, length = 100)
	private String nomeBusca;

	@Column(name = "criada_em", nullable = false, updatable = false)
	private LocalDateTime criadaEm;

	@Column(name = "criada_por", nullable = false, updatable = false)
	private Long criadaPor;

	public Familia(String nome, Long idUsuaria, LocalDateTime agora) {
		renomear(nome);
		this.criadaEm = agora;
		this.criadaPor = idUsuaria;
	}

	public void renomear(String nome) {
		this.nome = nome.strip().replaceAll("\\s+", " ");
		this.nomeBusca = Texto.paraBusca(this.nome);
	}

}
