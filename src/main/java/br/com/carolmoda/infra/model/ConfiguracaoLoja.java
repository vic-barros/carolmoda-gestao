package br.com.carolmoda.infra.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Configurações da loja (RF50, RF41). Existe uma linha só, criada pela migração com valores padrão.
 */
@Entity
@Table(name = "configuracao_loja")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ConfiguracaoLoja {

	public static final int ID = 1;

	@Id
	private Integer id;

	/** Lock otimista: muda a cada gravação; quem salva a partir de uma versão velha recebe 409. */
	@Version
	private long versao;

	@Column(name = "nome_da_loja", nullable = false, length = 100)
	private String nomeDaLoja;

	@Column(name = "razao_social", length = 150)
	private String razaoSocial;

	@Column(length = 14)
	private String cnpj;

	@Column(length = 200)
	private String endereco;

	@Column(length = 11)
	private String telefone;

	@Column(name = "chave_pix", length = 100)
	private String chavePix;

	@Column(name = "dias_de_antecedencia", nullable = false)
	private int diasDeAntecedencia;

	@Column(name = "texto_lembrete_a_vencer", nullable = false, length = 500)
	private String textoLembreteAVencer;

	@Column(name = "texto_lembrete_vencida", nullable = false, length = 500)
	private String textoLembreteVencida;

	@Column(name = "rodape_do_comprovante", length = 300)
	private String rodapeDoComprovante;

	@Column(name = "prazo_troca_dias", nullable = false)
	private int prazoTrocaDias;

	@Column(name = "atualizada_em")
	private LocalDateTime atualizadaEm;

	@Column(name = "atualizada_por")
	private Long atualizadaPor;

	public void atualizar(Dados dados, Long idUsuaria, LocalDateTime agora) {
		this.nomeDaLoja = dados.nomeDaLoja();
		this.razaoSocial = dados.razaoSocial();
		this.cnpj = dados.cnpj();
		this.endereco = dados.endereco();
		this.telefone = dados.telefone();
		this.chavePix = dados.chavePix();
		this.diasDeAntecedencia = dados.diasDeAntecedencia();
		this.textoLembreteAVencer = dados.textoLembreteAVencer();
		this.textoLembreteVencida = dados.textoLembreteVencida();
		this.rodapeDoComprovante = dados.rodapeDoComprovante();
		this.prazoTrocaDias = dados.prazoTrocaDias();
		this.atualizadaEm = agora;
		this.atualizadaPor = idUsuaria;
	}

	/** Valores já normalizados (CNPJ e telefone só com dígitos, vazios como null). */
	public record Dados(String nomeDaLoja, String razaoSocial, String cnpj, String endereco, String telefone,
			String chavePix, int diasDeAntecedencia, String textoLembreteAVencer, String textoLembreteVencida,
			String rodapeDoComprovante, int prazoTrocaDias) {
	}

}
