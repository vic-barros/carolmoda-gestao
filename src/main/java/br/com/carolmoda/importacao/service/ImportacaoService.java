package br.com.carolmoda.importacao.service;

import java.math.BigDecimal;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.crediario.dto.CompraDoPapel;
import br.com.carolmoda.crediario.dto.ConferenciaDaFicha.ErroDeLinha;
import br.com.carolmoda.crediario.dto.ConferenciaDaFicha;
import br.com.carolmoda.crediario.dto.FichaDoPapel;
import br.com.carolmoda.crediario.dto.GravacaoDoPapel;
import br.com.carolmoda.crediario.service.ImportacaoDoCrediario;
import br.com.carolmoda.importacao.dto.ConferenciaDaImportacao;
import br.com.carolmoda.importacao.dto.FichaConferida;
import br.com.carolmoda.importacao.dto.ImportacaoResumo;
import br.com.carolmoda.importacao.model.Importacao;
import br.com.carolmoda.importacao.repository.ImportacaoRepository;
import br.com.carolmoda.importacao.service.InterpretadorDaPlanilha.Interpretacao;
import br.com.carolmoda.seguranca.service.UsuarioAtual;
import br.com.carolmoda.shared.exception.RegraDeNegocioException;
import br.com.carolmoda.shared.util.Datas;
import br.com.carolmoda.shared.util.Dinheiro;
import br.com.carolmoda.shared.util.Texto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Importação das fichas do crediário em papel (RF37), em duas chamadas:
 * <ol>
 * <li><b>conferir</b>: lê o arquivo, interpreta as linhas e confere contra o cadastro. Não grava nada; devolve
 * os erros por linha e o que vai acontecer com cada cliente.</li>
 * <li><b>importar</b>: recebe o mesmo arquivo, faz a mesma conferência e, se não houver erro, grava tudo numa
 * transação só. Ou entra a planilha inteira, ou não entra nada.</li>
 * </ol>
 * O arquivo é enviado de novo na segunda chamada (em vez de guardado no servidor entre as duas): assim o servidor
 * não precisa lembrar de nada, e o que é gravado é sempre conferido na hora.
 */
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class ImportacaoService {

	private final LeitorDePlanilha leitor;
	private final InterpretadorDaPlanilha interpretador;
	private final ImportacaoDoCrediario crediario;
	private final ImportacaoRepository importacoes;
	private final UsuarioAtual usuarioAtual;

	private final Clock relogio;

	@Transactional(readOnly = true)
	public ConferenciaDaImportacao conferir(String arquivo, byte[] bytes) {
		return conferencia(arquivo, bytes).resultado();
	}

	public ImportacaoResumo importar(String arquivo, byte[] bytes) {
		Conferencia c = conferencia(arquivo, bytes);
		ConferenciaDaImportacao r = c.resultado();
		if (!r.podeImportar()) {
			int n = r.erros().size();
			throw new RegraDeNegocioException("A planilha tem %d %s. Corrija e confira de novo."
					.formatted(n, n == 1 ? "problema" : "problemas"));
		}
		Importacao importacao = importacoes.save(new Importacao(nomeDoArquivo(arquivo), c.hash(), r.linhas(),
				r.clientesNovas(), r.clientesExistentes(), r.familiasNovas(), r.compras(), r.valorTotal(),
				usuarioAtual.obter().id(), LocalDateTime.now(relogio)));
		GravacaoDoPapel gravacao = crediario.gravar(importacao.getId(), c.fichas());
		if (gravacao.compras() != r.compras() || gravacao.clientesNovas() != r.clientesNovas()) {
			// Não deveria acontecer: conferência e gravação usam as mesmas regras. Se acontecer, desfaz tudo.
			throw new IllegalStateException("A gravação não bateu com a conferência: " + gravacao + " x " + r);
		}
		log.info("Importação {} ({}): {} compras de {} clientes, {}", importacao.getId(), importacao.getArquivo(),
				r.compras(), r.fichas().size(), Dinheiro.formatar(r.valorTotal()));
		return resumo(importacao);
	}

	@Transactional(readOnly = true)
	public List<ImportacaoResumo> listar() {
		return importacoes.findAllByOrderByImportadaEmDesc().stream().map(ImportacaoService::resumo).toList();
	}

	/** A conferência e o que importar precisa dela: as fichas lidas e o hash do arquivo. */
	private record Conferencia(ConferenciaDaImportacao resultado, List<FichaDoPapel> fichas, String hash) {
	}

	private Conferencia conferencia(String arquivo, byte[] bytes) {
		String nome = nomeDoArquivo(arquivo);
		String hash = hash(bytes);
		Optional<Importacao> jaImportada = importacoes.findByHashArquivo(hash);
		if (jaImportada.isPresent()) {
			ErroDeLinha erro = new ErroDeLinha(null, null, "Esta planilha já foi importada em %s."
					.formatted(Datas.formatar(jaImportada.get().getImportadaEm())));
			return new Conferencia(vazia(nome, List.of(erro)), List.of(), hash);
		}

		LocalDate hoje = LocalDate.now(relogio);
		Interpretacao lida = interpretador.interpretar(leitor.ler(bytes), hoje);
		List<FichaDoPapel> fichas = lida.fichas();
		List<ConferenciaDaFicha> conferidas = crediario.conferir(fichas);

		List<ErroDeLinha> erros = new ArrayList<>(lida.erros());
		conferidas.forEach(c -> erros.addAll(c.erros()));
		erros.sort(Comparator.comparing(ErroDeLinha::linha, Comparator.nullsFirst(Comparator.naturalOrder())));

		List<FichaConferida> lista = new ArrayList<>();
		BigDecimal total = Dinheiro.ZERO;
		BigDecimal vencido = Dinheiro.ZERO;
		int compras = 0;
		Set<String> familiasNovas = new HashSet<>();
		for (int i = 0; i < fichas.size(); i++) {
			FichaDoPapel f = fichas.get(i);
			ConferenciaDaFicha c = conferidas.get(i);
			List<Integer> linhas = f.compras().stream().map(CompraDoPapel::linha).toList();
			BigDecimal valor = Dinheiro.somar(f.compras().stream().map(CompraDoPapel::valorEmAberto).toList());
			BigDecimal jaVencido = Dinheiro.somar(f.compras().stream().filter(k -> k.vencimento().isBefore(hoje))
					.map(CompraDoPapel::valorEmAberto).toList());
			LocalDate proximo = f.compras().stream().map(CompraDoPapel::vencimento).filter(d -> !d.isBefore(hoje))
					.min(Comparator.naturalOrder()).orElse(null);
			boolean temErro = erros.stream().anyMatch(e -> e.linha() != null && linhas.contains(e.linha()));
			lista.add(new FichaConferida(f.nome(), f.telefone(), f.cpf(), f.familia(), c.familiaNova(), c.clienteId(),
					c.nomeNoSistema(), linhas, f.compras().size(), valor, jaVencido, proximo, c.avisos(), temErro));
			total = total.add(valor);
			vencido = vencido.add(jaVencido);
			compras += f.compras().size();
			if (c.familiaNova()) {
				familiasNovas.add(Texto.paraBusca(f.familia()));
			}
		}
		int existentes = (int) conferidas.stream().filter(c -> c.clienteId() != null).count();
		ConferenciaDaImportacao resultado = new ConferenciaDaImportacao(nome, erros.isEmpty() && compras > 0,
				lida.linhasComDados(), compras, total, vencido, fichas.size() - existentes, existentes,
				familiasNovas.size(), erros, lista);
		return new Conferencia(resultado, fichas, hash);
	}

	private static ConferenciaDaImportacao vazia(String arquivo, List<ErroDeLinha> erros) {
		return new ConferenciaDaImportacao(arquivo, false, 0, 0, Dinheiro.ZERO, Dinheiro.ZERO, 0, 0, 0, erros, List.of());
	}

	/** Só o nome, sem a pasta ("C:\Users\...\fichas.xlsx" → "fichas.xlsx"), com até 200 caracteres. */
	static String nomeDoArquivo(String arquivo) {
		if (arquivo == null || arquivo.isBlank()) {
			return "planilha";
		}
		String nome = arquivo.substring(Math.max(arquivo.lastIndexOf('/'), arquivo.lastIndexOf('\\')) + 1).strip();
		return nome.length() > 200 ? nome.substring(0, 200) : nome;
	}

	private static String hash(byte[] bytes) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	private static ImportacaoResumo resumo(Importacao i) {
		return new ImportacaoResumo(i.getId(), i.getArquivo(), i.getLinhas(), i.getClientesNovas(),
				i.getClientesExistentes(), i.getFamiliasNovas(), i.getCompras(), i.getValorTotal(), i.getImportadaEm(),
				i.getImportadaPor());
	}

}
