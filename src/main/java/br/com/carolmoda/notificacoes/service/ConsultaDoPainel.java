package br.com.carolmoda.notificacoes.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.crediario.dto.ParcelaEmAberto;
import br.com.carolmoda.crediario.dto.SituacaoDaParcela;
import br.com.carolmoda.crediario.service.ConsultaDoCrediario;
import br.com.carolmoda.infra.dto.ConfiguracaoDaLoja;
import br.com.carolmoda.infra.service.ConfiguracaoService;
import br.com.carolmoda.notificacoes.dto.AvisoDeParcela;
import br.com.carolmoda.notificacoes.dto.ContadorDeAvisos;
import br.com.carolmoda.notificacoes.dto.PainelDeVencimentos;
import br.com.carolmoda.notificacoes.repository.LembreteEnviadoRepository;
import br.com.carolmoda.shared.util.Datas;
import br.com.carolmoda.shared.util.Dinheiro;
import br.com.carolmoda.shared.util.WhatsApp;
import lombok.RequiredArgsConstructor;

/**
 * Painel de vencimentos e contador do topo, com a mensagem de lembrete pronta para o WhatsApp (RF39–RF42). Tudo é
 * calculado na hora a partir das parcelas em aberto do crediário, então funciona sem internet (RN17); só o envio pelo
 * WhatsApp precisa dela. Só leitura; gravar que o lembrete foi mandado é o {@link LembreteService}.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ConsultaDoPainel {

	private final ConsultaDoCrediario consulta;
	private final ConfiguracaoService configuracoes;
	private final LembreteEnviadoRepository lembretes;

	private final Clock relogio;

	public PainelDeVencimentos painel() {
		LocalDate hoje = LocalDate.now(relogio);
		ConfiguracaoDaLoja loja = configuracoes.atual();
		List<ParcelaEmAberto> abertas = consulta.parcelasEmAberto(null, hoje.plusDays(loja.diasDeAntecedencia()), null,
				null);
		Map<Long, LocalDateTime> ultimos = new HashMap<>();
		if (!abertas.isEmpty()) {
			lembretes.ultimos(abertas.stream().map(ParcelaEmAberto::parcelaId).toList())
					.forEach(u -> ultimos.put(u.getParcelaId(), u.getEnviadoEm()));
		}
		List<AvisoDeParcela> avisos = abertas.stream().map(p -> aviso(p, loja, hoje, ultimos.get(p.parcelaId()))).toList();

		List<AvisoDeParcela> vencidas = filtrar(avisos, SituacaoDaParcela.VENCIDA);
		List<AvisoDeParcela> vencemHoje = filtrar(avisos, SituacaoDaParcela.VENCE_HOJE);
		List<AvisoDeParcela> aVencer = filtrar(avisos, SituacaoDaParcela.A_VENCER);
		return new PainelDeVencimentos(hoje, loja.diasDeAntecedencia(), vencidas, vencemHoje, aVencer, somar(vencidas),
				somar(vencemHoje), somar(aVencer), new ContadorDeAvisos(avisos.size(), vencidas.size(), vencemHoje.size(),
						aVencer.size()));
	}

	/** Só os números, para o contador do topo, que a tela consulta várias vezes ao dia (RF40). */
	public ContadorDeAvisos contador() {
		LocalDate hoje = LocalDate.now(relogio);
		int antecedencia = configuracoes.atual().diasDeAntecedencia();
		List<ParcelaEmAberto> abertas = consulta.parcelasEmAberto(null, hoje.plusDays(antecedencia), null, null);
		int vencidas = contar(abertas, SituacaoDaParcela.VENCIDA);
		int hojeVence = contar(abertas, SituacaoDaParcela.VENCE_HOJE);
		int aVencer = contar(abertas, SituacaoDaParcela.A_VENCER);
		return new ContadorDeAvisos(abertas.size(), vencidas, hojeVence, aVencer);
	}

	private static AvisoDeParcela aviso(ParcelaEmAberto p, ConfiguracaoDaLoja loja, LocalDate hoje,
			LocalDateTime ultimoLembrete) {
		String modelo = p.situacao() == SituacaoDaParcela.VENCIDA ? loja.textoLembreteVencida()
				: loja.textoLembreteAVencer();
		String mensagem = modelo
				.replace("{nome}", primeiroNome(p.nomeDaCliente()))
				.replace("{valor}", Dinheiro.formatar(p.saldo()))
				.replace("{vencimento}", Datas.formatar(p.vencimento()))
				.replace("{loja}", loja.nomeDaLoja())
				.replace("{chavePix}", loja.chavePix() == null ? "" : loja.chavePix());
		long paraVencer = p.situacao() == SituacaoDaParcela.VENCIDA ? 0 : ChronoUnit.DAYS.between(hoje, p.vencimento());
		return new AvisoDeParcela(p.parcelaId(), p.contaId(), p.clienteId(), p.nomeDaCliente(), p.telefone(), p.numero(),
				p.totalDeParcelas(), p.vencimento(), p.saldo(), p.situacao(), p.diasDeAtraso(), paraVencer, ultimoLembrete,
				mensagem, WhatsApp.link(p.telefone(), mensagem));
	}

	private static String primeiroNome(String nome) {
		return nome.strip().split("\\s+")[0];
	}

	private static List<AvisoDeParcela> filtrar(List<AvisoDeParcela> avisos, SituacaoDaParcela situacao) {
		return avisos.stream().filter(a -> a.situacao() == situacao).toList();
	}

	private static int contar(List<ParcelaEmAberto> abertas, SituacaoDaParcela situacao) {
		return (int) abertas.stream().filter(p -> p.situacao() == situacao).count();
	}

	private static BigDecimal somar(List<AvisoDeParcela> avisos) {
		return Dinheiro.somar(avisos.stream().map(AvisoDeParcela::saldo).toList());
	}

}
