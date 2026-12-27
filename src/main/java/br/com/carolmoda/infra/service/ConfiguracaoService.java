package br.com.carolmoda.infra.service;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.infra.dto.ConfiguracaoDaLoja;
import br.com.carolmoda.infra.dto.DadosDaLoja;
import br.com.carolmoda.infra.dto.NovaConfiguracaoDaLoja;
import br.com.carolmoda.infra.model.ConfiguracaoLoja;
import br.com.carolmoda.infra.repository.ConfiguracaoLojaRepository;
import br.com.carolmoda.seguranca.service.UsuarioAtual;
import br.com.carolmoda.shared.exception.ConflitoDeEdicaoException;
import br.com.carolmoda.shared.exception.RegraDeNegocioException;
import br.com.carolmoda.shared.util.Texto;
import lombok.RequiredArgsConstructor;

/**
 * Configurações da loja (RF50, RF41): dados do comprovante, chave Pix, antecedência do aviso e textos dos lembretes.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class ConfiguracaoService {

	private final ConfiguracaoLojaRepository configuracoes;
	private final UsuarioAtual usuarioAtual;

	private final Clock relogio;

	@Transactional(readOnly = true)
	public ConfiguracaoDaLoja atual() {
		return resumo(carregar());
	}

	/** Só o que sai no comprovante e no recibo. */
	@Transactional(readOnly = true)
	public DadosDaLoja dadosDaLoja() {
		ConfiguracaoLoja c = carregar();
		return new DadosDaLoja(c.getNomeDaLoja(), c.getRazaoSocial(), c.getCnpj(), c.getEndereco(), c.getTelefone(),
				c.getRodapeDoComprovante());
	}

	/** Até quantos dias depois da compra dá para trocar ou devolver (RN22). */
	@Transactional(readOnly = true)
	public int prazoTrocaDias() {
		return carregar().getPrazoTrocaDias();
	}

	public ConfiguracaoDaLoja atualizar(NovaConfiguracaoDaLoja nova) {
		String cnpj = Texto.vazioComoNulo(Texto.somenteDigitos(nova.cnpj()));
		if (cnpj != null && cnpj.length() != 14) {
			throw new RegraDeNegocioException("O CNPJ precisa ter 14 dígitos.");
		}
		String telefone = Texto.vazioComoNulo(Texto.somenteDigitos(nova.telefone()));
		if (telefone != null && (telefone.length() < 10 || telefone.length() > 11)) {
			throw new RegraDeNegocioException("Informe o telefone com DDD, por exemplo (79) 99812-4410.");
		}
		ConfiguracaoLoja configuracao = carregar();
		ConflitoDeEdicaoException.conferir(nova.versao(), configuracao.getVersao());
		configuracao.atualizar(new ConfiguracaoLoja.Dados(nova.nomeDaLoja().strip(), Texto.vazioComoNulo(nova.razaoSocial()),
				cnpj, Texto.vazioComoNulo(nova.endereco()), telefone, Texto.vazioComoNulo(nova.chavePix()),
				nova.diasDeAntecedencia(), nova.textoLembreteAVencer().strip(), nova.textoLembreteVencida().strip(),
				Texto.vazioComoNulo(nova.rodapeDoComprovante()),
				nova.prazoTrocaDias() != null ? nova.prazoTrocaDias() : configuracao.getPrazoTrocaDias()),
				usuarioAtual.obter().id(), LocalDateTime.now(relogio));
		configuracoes.flush();
		return resumo(configuracao);
	}

	private ConfiguracaoLoja carregar() {
		return configuracoes.findById(ConfiguracaoLoja.ID)
				.orElseThrow(() -> new IllegalStateException("A configuração da loja não existe no banco (migração V9)."));
	}

	private static ConfiguracaoDaLoja resumo(ConfiguracaoLoja c) {
		return new ConfiguracaoDaLoja(c.getNomeDaLoja(), c.getRazaoSocial(), c.getCnpj(), c.getEndereco(), c.getTelefone(),
				c.getChavePix(), c.getDiasDeAntecedencia(), c.getTextoLembreteAVencer(), c.getTextoLembreteVencida(),
				c.getRodapeDoComprovante(), c.getPrazoTrocaDias(), c.getAtualizadaEm(), c.getAtualizadaPor(), c.getVersao());
	}

}
