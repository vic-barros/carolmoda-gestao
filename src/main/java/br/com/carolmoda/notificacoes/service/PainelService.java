package br.com.carolmoda.notificacoes.service;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.crediario.dto.ParcelaEmAberto;
import br.com.carolmoda.crediario.dto.SituacaoDaParcela;
import br.com.carolmoda.crediario.service.CrediarioService;
import br.com.carolmoda.infra.dto.ConfiguracaoDaLoja;
import br.com.carolmoda.infra.service.ConfiguracaoService;
import br.com.carolmoda.notificacoes.dto.AvisoDeParcela;
import br.com.carolmoda.notificacoes.dto.ContadorDeAvisos;
import br.com.carolmoda.notificacoes.dto.LembreteRegistrado;
import br.com.carolmoda.notificacoes.dto.PainelDeVencimentos;
import br.com.carolmoda.notificacoes.model.LembreteEnviado;
import br.com.carolmoda.notificacoes.repository.LembreteEnviadoRepository;
import br.com.carolmoda.seguranca.service.UsuarioAtual;
import br.com.carolmoda.shared.util.Dinheiro;
import lombok.RequiredArgsConstructor;

/**
 * Painel de vencimentos, contador do topo e lembretes por WhatsApp (RF39–RF43). Tudo é calculado na hora a partir
 * das parcelas em aberto do crediário, então funciona sem internet (RN17); só o envio pelo WhatsApp precisa dela.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class PainelService {

	private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

	private final CrediarioService crediario;
	private final ConfiguracaoService configuracoes;
	private final LembreteEnviadoRepository lembretes;
	private final UsuarioAtual usuarioAtual;

	@Transactional(readOnly = true)
	public PainelDeVencimentos painel() {
		LocalDate hoje = LocalDate.now();
		ConfiguracaoDaLoja loja = configuracoes.atual();
		List<ParcelaEmAberto> abertas = crediario.parcelasEmAberto(null, hoje.plusDays(loja.diasDeAntecedencia()), null,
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
	@Transactional(readOnly = true)
	public ContadorDeAvisos contador() {
		LocalDate hoje = LocalDate.now();
		int antecedencia = configuracoes.atual().diasDeAntecedencia();
		List<ParcelaEmAberto> abertas = crediario.parcelasEmAberto(null, hoje.plusDays(antecedencia), null, null);
		int vencidas = contar(abertas, SituacaoDaParcela.VENCIDA);
		int hojeVence = contar(abertas, SituacaoDaParcela.VENCE_HOJE);
		int aVencer = contar(abertas, SituacaoDaParcela.A_VENCER);
		return new ContadorDeAvisos(abertas.size(), vencidas, hojeVence, aVencer);
	}

	/** Registra que o lembrete da parcela foi aberto no WhatsApp (RF43). A tela chama ao clicar no botão. */
	public LembreteRegistrado registrarLembrete(Long parcelaId) {
		crediario.exigirParcela(parcelaId);
		LembreteEnviado lembrete = lembretes.save(new LembreteEnviado(parcelaId, usuarioAtual.obter().id()));
		return new LembreteRegistrado(parcelaId, lembrete.getEnviadoEm(), lembrete.getEnviadoPor());
	}

	private static AvisoDeParcela aviso(ParcelaEmAberto p, ConfiguracaoDaLoja loja, LocalDate hoje,
			LocalDateTime ultimoLembrete) {
		String modelo = p.situacao() == SituacaoDaParcela.VENCIDA ? loja.textoLembreteVencida()
				: loja.textoLembreteAVencer();
		String mensagem = modelo
				.replace("{nome}", primeiroNome(p.nomeDaCliente()))
				.replace("{valor}", Dinheiro.formatar(p.saldo()))
				.replace("{vencimento}", p.vencimento().format(DATA))
				.replace("{loja}", loja.nomeDaLoja())
				.replace("{chavePix}", loja.chavePix() == null ? "" : loja.chavePix());
		long paraVencer = p.situacao() == SituacaoDaParcela.VENCIDA ? 0 : ChronoUnit.DAYS.between(hoje, p.vencimento());
		return new AvisoDeParcela(p.parcelaId(), p.contaId(), p.clienteId(), p.nomeDaCliente(), p.telefone(), p.numero(),
				p.totalDeParcelas(), p.vencimento(), p.saldo(), p.situacao(), p.diasDeAtraso(), paraVencer, ultimoLembrete,
				mensagem, linkWhatsApp(p.telefone(), mensagem));
	}

	/** Link do WhatsApp (wa.me) com o DDI do Brasil e a mensagem já escrita. */
	static String linkWhatsApp(String telefone, String mensagem) {
		String texto = URLEncoder.encode(mensagem, StandardCharsets.UTF_8).replace("+", "%20");
		return "https://wa.me/55" + telefone + "?text=" + texto;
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
