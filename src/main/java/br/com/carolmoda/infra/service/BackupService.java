package br.com.carolmoda.infra.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.infra.config.PropriedadesDeBackup;
import br.com.carolmoda.infra.dto.BackupResumo;
import br.com.carolmoda.infra.dto.MotivoDoBackup;
import br.com.carolmoda.infra.dto.SituacaoDaCopia;
import br.com.carolmoda.infra.dto.SituacaoDoBackup;
import br.com.carolmoda.infra.model.BackupRealizado;
import br.com.carolmoda.infra.repository.BackupRealizadoRepository;
import br.com.carolmoda.shared.exception.RegraDeNegocioException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Backup do banco (RNF06): uma cópia nesta máquina, outra na pasta que o Google Drive sincroniza e outra no HD
 * externo, se ele estiver ligado. Cada pasta guarda os últimos {@code manter} arquivos.
 * <p>
 * O computador da loja fica desligado à noite, então o backup roda ao fechar o caixa e ao iniciar o sistema
 * (se o último tiver mais de um dia), além do botão das Configurações.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BackupService {

	static final String PREFIXO = "carolmoda-";
	static final String EXTENSAO = ".dump";
	private static final String PARCIAL = ".parcial";
	private static final DateTimeFormatter NOME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss");
	private static final Duration PRAZO_EM_DIA = Duration.ofDays(2);

	private final GeradorDeDump gerador;
	private final PropriedadesDeBackup propriedades;
	private final BackupRealizadoRepository backups;
	private final ReentrantLock emAndamento = new ReentrantLock();

	private final Clock relogio;

	/**
	 * Faz o backup agora. Nunca lança exceção por falha do backup: ela fica registrada no histórico.
	 *
	 * Sem transação em volta de propósito: o pg_dump pode levar minutos, e o pool tem poucas conexões. Só o registro
	 * no histórico, no fim, usa o banco.
	 *
	 * @throws RegraDeNegocioException se outro backup estiver em andamento
	 */
	public BackupResumo fazer(MotivoDoBackup motivo, Long solicitadoPor) {
		if (!emAndamento.tryLock()) {
			throw new RegraDeNegocioException("Já tem um backup em andamento. Aguarde alguns segundos.");
		}
		try {
			return resumo(backups.save(executar(motivo, solicitadoPor)));
		}
		finally {
			emAndamento.unlock();
		}
	}

	/** Se não houve backup com sucesso nas últimas 24 horas (usado ao iniciar o sistema). */
	@Transactional(readOnly = true)
	public boolean precisaDeBackup() {
		return backups.findFirstBySituacaoOrderByConcluidoEmDescIdDesc(BackupRealizado.SUCESSO)
				.map(b -> b.getConcluidoEm().isBefore(LocalDateTime.now(relogio).minusDays(1)))
				.orElse(true);
	}

	@Transactional(readOnly = true)
	public SituacaoDoBackup situacao() {
		BackupResumo ultimo = backups.findFirstBySituacaoOrderByConcluidoEmDescIdDesc(BackupRealizado.SUCESSO)
				.map(BackupService::resumo).orElse(null);
		boolean emDia = ultimo != null && ultimo.concluidoEm().isAfter(LocalDateTime.now(relogio).minus(PRAZO_EM_DIA));
		String nuvem = vazioComoNulo(propriedades.pastaNuvem());
		String hd = vazioComoNulo(propriedades.pastaHd());
		return new SituacaoDoBackup(emDia, ultimo, Path.of(propriedades.pasta()).toAbsolutePath().toString(), nuvem,
				nuvem != null && Files.isDirectory(Path.of(nuvem)), hd, hd != null && Files.isDirectory(Path.of(hd)),
				backups.findTop10ByOrderByConcluidoEmDescIdDesc().stream().map(BackupService::resumo).toList());
	}

	private BackupRealizado executar(MotivoDoBackup motivo, Long solicitadoPor) {
		LocalDateTime inicio = LocalDateTime.now(relogio);
		String nome = PREFIXO + inicio.format(NOME) + EXTENSAO;
		Path pasta = Path.of(propriedades.pasta());
		Path parcial = pasta.resolve(nome + PARCIAL);
		Path arquivo = pasta.resolve(nome);
		try {
			Files.createDirectories(pasta);
			apagarSobrasInterrompidas(pasta);
			gerador.gerar(parcial);
			// Só ganha o nome final depois de completo: um backup interrompido nunca parece bom.
			Files.move(parcial, arquivo, StandardCopyOption.REPLACE_EXISTING);
			long tamanho = Files.size(arquivo);
			apagarAntigos(pasta);
			SituacaoDaCopia nuvem = copiar(arquivo, propriedades.pastaNuvem());
			SituacaoDaCopia hd = copiar(arquivo, propriedades.pastaHd());
			log.info("Backup {} concluído ({} bytes; nuvem: {}; HD: {})", nome, tamanho, nuvem, hd);
			return BackupRealizado.sucesso(motivo, inicio, nome, tamanho, nuvem, hd, solicitadoPor, LocalDateTime.now(relogio));
		}
		catch (Exception e) {
			log.error("Backup falhou", e);
			apagarSemErro(parcial);
			String mensagem = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
			return BackupRealizado.falha(motivo, inicio, mensagem, solicitadoPor, LocalDateTime.now(relogio));
		}
	}

	/** Copia para a pasta extra. Pasta vazia = não configurada; pasta que não dá para criar = indisponível. */
	private SituacaoDaCopia copiar(Path arquivo, String destino) {
		if (vazioComoNulo(destino) == null) {
			return SituacaoDaCopia.NAO_CONFIGURADA;
		}
		Path pasta = Path.of(destino);
		try {
			Files.createDirectories(pasta);
		}
		catch (IOException e) {
			log.warn("Pasta do backup indisponível: {}", destino);
			return SituacaoDaCopia.PASTA_INDISPONIVEL;
		}
		try {
			Files.copy(arquivo, pasta.resolve(arquivo.getFileName()), StandardCopyOption.REPLACE_EXISTING);
			apagarAntigos(pasta);
			return SituacaoDaCopia.OK;
		}
		catch (IOException e) {
			log.warn("Não consegui copiar o backup para {}", destino, e);
			return SituacaoDaCopia.FALHOU;
		}
	}

	/** Mantém só os {@code manter} backups mais novos da pasta (o nome tem data e hora, então a ordem é a do nome). */
	private void apagarAntigos(Path pasta) throws IOException {
		try (Stream<Path> arquivos = Files.list(pasta)) {
			List<Path> nossos = arquivos
					.filter(p -> p.getFileName().toString().startsWith(PREFIXO) && p.getFileName().toString().endsWith(EXTENSAO))
					.sorted(Comparator.comparing((Path p) -> p.getFileName().toString()).reversed())
					.toList();
			for (Path velho : nossos.stream().skip(Math.max(1, propriedades.manter())).toList()) {
				Files.deleteIfExists(velho);
			}
		}
	}

	/**
	 * Um backup interrompido no meio (computador desligado, sistema fechado) deixa o arquivo {@code .parcial}. Como só
	 * um backup roda por vez, qualquer {@code .parcial} que esteja na pasta agora é sobra e pode ir embora.
	 */
	private static void apagarSobrasInterrompidas(Path pasta) throws IOException {
		try (Stream<Path> arquivos = Files.list(pasta)) {
			for (Path sobra : arquivos.filter(p -> p.getFileName().toString().startsWith(PREFIXO)
					&& p.getFileName().toString().endsWith(EXTENSAO + PARCIAL)).toList()) {
				apagarSemErro(sobra);
			}
		}
	}

	private static void apagarSemErro(Path arquivo) {
		try {
			Files.deleteIfExists(arquivo);
		}
		catch (IOException e) {
			log.warn("Não consegui apagar {}", arquivo);
		}
	}

	private static String vazioComoNulo(String texto) {
		return texto == null || texto.isBlank() ? null : texto.strip();
	}

	private static BackupResumo resumo(BackupRealizado b) {
		return new BackupResumo(b.getId(), b.getMotivo(), b.getSituacao(), b.getIniciadoEm(), b.getConcluidoEm(),
				b.getArquivo(), b.getTamanhoBytes(), b.getCopiaNuvem(), b.getCopiaHd(), b.getErro(), b.getSolicitadoPor());
	}

}
