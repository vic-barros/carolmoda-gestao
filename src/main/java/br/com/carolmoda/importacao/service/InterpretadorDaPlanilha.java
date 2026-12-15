package br.com.carolmoda.importacao.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import br.com.carolmoda.crediario.dto.CompraDoPapel;
import br.com.carolmoda.crediario.dto.ConferenciaDaFicha.ErroDeLinha;
import br.com.carolmoda.crediario.dto.FichaDoPapel;
import br.com.carolmoda.importacao.service.LeitorDePlanilha.Celula;
import br.com.carolmoda.importacao.service.LeitorDePlanilha.LinhaCrua;
import br.com.carolmoda.shared.util.Datas;
import br.com.carolmoda.shared.util.Texto;

/**
 * Segunda etapa da importação: entende as linhas lidas do arquivo.
 * <ol>
 * <li>Acha a linha de títulos (pode haver um título da planilha acima dela) e em que posição está cada coluna.</li>
 * <li>Converte cada célula para o tipo certo (texto, data, dinheiro) e anota os erros com a linha e a coluna.</li>
 * <li>Junta as linhas da mesma cliente (mesmo nome e telefone) numa ficha só, com todas as compras dela.</li>
 * </ol>
 * Não consulta o banco: o que depende do que já está cadastrado fica para o crediário conferir.
 */
@Component
class InterpretadorDaPlanilha {

	private static final int LINHAS_PROCURANDO_TITULOS = 10;
	private static final BigDecimal VALOR_MAXIMO = new BigDecimal("100000");
	private static final BigDecimal RUIDO_DO_EXCEL = new BigDecimal("0.000001");
	private static final LocalDate DATA_MAIS_ANTIGA = LocalDate.of(2000, 1, 1);
	/** No Excel, data é o número de dias desde 30/12/1899 (o "dia zero" do Excel). */
	private static final LocalDate DIA_ZERO_DO_EXCEL = LocalDate.of(1899, 12, 30);
	private static final Pattern DATA_BR = Pattern.compile("(\\d{1,2})[/.-](\\d{1,2})[/.-](\\d{2}|\\d{4})");
	private static final Pattern DATA_ISO = Pattern.compile("(\\d{4})-(\\d{1,2})-(\\d{1,2})(?:[T ].*)?");

	/** Resultado: as fichas montadas, os erros e quantas linhas com dados a planilha tinha. */
	record Interpretacao(List<FichaDoPapel> fichas, List<ErroDeLinha> erros, int linhasComDados) {
	}

	Interpretacao interpretar(List<LinhaCrua> linhas, LocalDate hoje) {
		Optional<Integer> posicaoDosTitulos = acharTitulos(linhas);
		if (posicaoDosTitulos.isEmpty()) {
			return soErroGeral("Não achei a linha de títulos. A planilha precisa das colunas Nome, Telefone, "
					+ "Data da compra e Valor em aberto, como na planilha modelo.");
		}
		LinhaCrua titulos = linhas.get(posicaoDosTitulos.get());
		Map<Coluna, Integer> indice = indiceDasColunas(titulos);
		List<String> faltando = Arrays.stream(Coluna.values())
				.filter(c -> c.obrigatoria() && !indice.containsKey(c)).map(Coluna::rotulo).toList();
		if (!faltando.isEmpty()) {
			return soErroGeral("Faltam colunas na planilha: %s.".formatted(String.join(", ", faltando)));
		}

		List<ErroDeLinha> erros = new ArrayList<>();
		Map<String, Agrupada> porCliente = new LinkedHashMap<>();
		Map<String, Integer> linhaDoCpf = new HashMap<>();
		Map<String, String> chaveDoCpf = new HashMap<>();
		int comDados = 0;
		for (LinhaCrua linha : linhas.subList(posicaoDosTitulos.get() + 1, linhas.size())) {
			if (linha.vazia()) {
				continue;
			}
			comDados++;
			Optional<LinhaLida> lida = lerLinha(linha, indice, hoje, erros);
			if (lida.isEmpty()) {
				continue;
			}
			LinhaLida l = lida.get();
			String chave = Texto.paraBusca(l.nome()) + "|" + l.telefone();
			Agrupada grupo = porCliente.get(chave);
			if (grupo == null) {
				grupo = new Agrupada(l);
				porCliente.put(chave, grupo);
			} else if (!grupo.juntar(l, erros)) {
				continue;
			}
			if (l.cpf() != null) {
				String outraChave = chaveDoCpf.putIfAbsent(l.cpf(), chave);
				if (outraChave != null && !outraChave.equals(chave)) {
					erros.add(new ErroDeLinha(linha.numero(), Coluna.CPF.rotulo(),
							"Este CPF já está na linha %d, com outro nome ou telefone.".formatted(linhaDoCpf.get(l.cpf()))));
				}
				linhaDoCpf.putIfAbsent(l.cpf(), linha.numero());
			}
		}
		if (comDados == 0) {
			return soErroGeral("A planilha não tem nenhuma compra preenchida embaixo dos títulos.");
		}
		List<FichaDoPapel> fichas = porCliente.values().stream().map(Agrupada::ficha).toList();
		return new Interpretacao(fichas, erros, comDados);
	}

	private static Interpretacao soErroGeral(String mensagem) {
		return new Interpretacao(List.of(), List.of(new ErroDeLinha(null, null, mensagem)), 0);
	}

	// ---------------------------------------------------------------- 1. títulos

	/** A linha de títulos é a primeira (entre as 10 primeiras) que tem pelo menos as colunas Nome e Valor. */
	private static Optional<Integer> acharTitulos(List<LinhaCrua> linhas) {
		for (int i = 0; i < Math.min(LINHAS_PROCURANDO_TITULOS, linhas.size()); i++) {
			Map<Coluna, Integer> indice = indiceDasColunas(linhas.get(i));
			if (indice.containsKey(Coluna.NOME) && indice.containsKey(Coluna.VALOR_EM_ABERTO)) {
				return Optional.of(i);
			}
		}
		return Optional.empty();
	}

	private static Map<Coluna, Integer> indiceDasColunas(LinhaCrua titulos) {
		Map<Coluna, Integer> indice = new EnumMap<>(Coluna.class);
		for (int i = 0; i < titulos.celulas().size(); i++) {
			String texto = titulos.celulas().get(i).texto();
			if (texto != null) {
				final int posicao = i;
				Coluna.peloTitulo(texto).ifPresent(c -> indice.putIfAbsent(c, posicao));
			}
		}
		return indice;
	}

	// ---------------------------------------------------------------- 2. cada linha

	/** Uma linha que passou por todas as conversões. */
	private record LinhaLida(int numero, String nome, String telefone, String cpf, String endereco, String familia,
			CompraDoPapel compra) {
	}

	/**
	 * Converte as células de uma linha. Junta todos os erros da linha (não para no primeiro), para a usuária
	 * corrigir tudo de uma vez; se houver algum, a linha não vira compra.
	 */
	private static Optional<LinhaLida> lerLinha(LinhaCrua linha, Map<Coluna, Integer> indice, LocalDate hoje,
			List<ErroDeLinha> erros) {
		int n = linha.numero();
		int errosAntes = erros.size();
		Leitura leitura = new Leitura(linha, indice, erros);

		String nome = leitura.texto(Coluna.NOME, 120);
		if (nome == null) {
			leitura.erro(Coluna.NOME, "Informe o nome da cliente.");
		}

		String telefone = leitura.digitos(Coluna.TELEFONE);
		if (telefone == null) {
			leitura.erro(Coluna.TELEFONE, "Informe o telefone.");
		} else if (telefone.length() < 10 || telefone.length() > 11) {
			leitura.erro(Coluna.TELEFONE, "Telefone com DDD tem 10 ou 11 números, como (79) 99812-4410.");
		}

		String cpf = leitura.digitos(Coluna.CPF);
		if (cpf != null && leitura.celula(Coluna.CPF).numero() != null && cpf.length() < 11) {
			cpf = "0".repeat(11 - cpf.length()) + cpf; // o Excel some com os zeros da frente de um CPF digitado como número
		}
		if (cpf != null && !cpfValido(cpf)) {
			leitura.erro(Coluna.CPF, "CPF inválido. Confira os números ou deixe em branco.");
		}

		String endereco = leitura.texto(Coluna.ENDERECO, 200);
		String familia = leitura.texto(Coluna.FAMILIA, 100);
		String descricao = leitura.texto(Coluna.DESCRICAO, 200);

		LocalDate dataDaCompra = leitura.data(Coluna.DATA_DA_COMPRA);
		if (dataDaCompra == null && leitura.celula(Coluna.DATA_DA_COMPRA).vazia()) {
			leitura.erro(Coluna.DATA_DA_COMPRA, "Informe a data da compra.");
		} else if (dataDaCompra != null && dataDaCompra.isAfter(hoje)) {
			leitura.erro(Coluna.DATA_DA_COMPRA, "A data da compra está no futuro.");
		}

		BigDecimal valor = leitura.dinheiro(Coluna.VALOR_EM_ABERTO);
		if (valor == null && leitura.celula(Coluna.VALOR_EM_ABERTO).vazia()) {
			leitura.erro(Coluna.VALOR_EM_ABERTO, "Informe quanto a cliente ainda deve desta compra.");
		} else if (valor != null && valor.signum() <= 0) {
			leitura.erro(Coluna.VALOR_EM_ABERTO, "O valor em aberto precisa ser maior que zero. Compra quitada não precisa entrar.");
		} else if (valor != null && valor.compareTo(VALOR_MAXIMO) > 0) {
			leitura.erro(Coluna.VALOR_EM_ABERTO, "Valor alto demais para uma compra (acima de R$ 100.000,00). Confira.");
		}

		// Vencimento em branco: um mês depois da compra, como o crediário da loja (RF38).
		LocalDate vencimento = leitura.data(Coluna.VENCIMENTO);
		if (vencimento == null && dataDaCompra != null && leitura.celula(Coluna.VENCIMENTO).vazia()) {
			vencimento = dataDaCompra.plusMonths(1);
		}
		if (vencimento != null && dataDaCompra != null && vencimento.isBefore(dataDaCompra)) {
			leitura.erro(Coluna.VENCIMENTO, "O vencimento está antes da data da compra.");
		}

		if (erros.size() > errosAntes) {
			return Optional.empty();
		}
		return Optional.of(new LinhaLida(n, nome, telefone, cpf, endereco, familia,
				new CompraDoPapel(n, dataDaCompra, descricao, valor, vencimento)));
	}

	/** Lê as células de uma linha pela coluna, anotando erros de formato. */
	private record Leitura(LinhaCrua linha, Map<Coluna, Integer> indice, List<ErroDeLinha> erros) {

		Celula celula(Coluna coluna) {
			Integer i = indice.get(coluna);
			return i == null ? Celula.VAZIA : linha.celula(i);
		}

		void erro(Coluna coluna, String mensagem) {
			erros.add(new ErroDeLinha(linha.numero(), coluna.rotulo(), mensagem));
		}

		String texto(Coluna coluna, int tamanhoMaximo) {
			Celula c = celula(coluna);
			String texto = c.numero() != null ? c.numero().stripTrailingZeros().toPlainString()
					: Texto.vazioComoNulo(c.texto());
			if (texto == null) {
				return null;
			}
			texto = texto.replaceAll("\\s+", " ");
			if (texto.length() > tamanhoMaximo) {
				erro(coluna, "Use no máximo %d caracteres.".formatted(tamanhoMaximo));
				return null;
			}
			return texto;
		}

		/** Telefone e CPF: só os números, venham como texto "(79) 99812-4410" ou como número 79998124410. */
		String digitos(Coluna coluna) {
			Celula c = celula(coluna);
			String texto = c.numero() != null ? c.numero().stripTrailingZeros().toPlainString() : c.texto();
			return Texto.vazioComoNulo(Texto.somenteDigitos(texto));
		}

		/** Data: número do Excel, "10/11/2026", "10/11/26", "10-11-2026" ou "2026-11-10". */
		LocalDate data(Coluna coluna) {
			Celula c = celula(coluna);
			if (c.vazia()) {
				return null;
			}
			LocalDate data = null;
			if (c.numero() != null) {
				data = DIA_ZERO_DO_EXCEL.plusDays(c.numero().longValue());
			} else {
				String texto = c.texto().strip();
				Matcher br = DATA_BR.matcher(texto);
				Matcher iso = DATA_ISO.matcher(texto);
				try {
					if (br.matches()) {
						int ano = Integer.parseInt(br.group(3));
						data = LocalDate.of(ano < 100 ? 2000 + ano : ano, Integer.parseInt(br.group(2)),
								Integer.parseInt(br.group(1)));
					} else if (iso.matches()) {
						data = LocalDate.of(Integer.parseInt(iso.group(1)), Integer.parseInt(iso.group(2)),
								Integer.parseInt(iso.group(3)));
					}
				} catch (DateTimeException e) {
					erro(coluna, "\"%s\" não é uma data que existe.".formatted(texto));
					return null;
				}
			}
			if (data == null) {
				erro(coluna, "Não entendi a data \"%s\". Use dia/mês/ano, como 10/11/2026.".formatted(c.texto().strip()));
				return null;
			}
			if (data.isBefore(DATA_MAIS_ANTIGA)) {
				erro(coluna, "Data muito antiga (%s). Confira o ano.".formatted(Datas.formatar(data)));
				return null;
			}
			return data;
		}

		/** Dinheiro: número do Excel, "R$ 1.234,50", "1234,50" ou "1234.50". */
		BigDecimal dinheiro(Coluna coluna) {
			Celula c = celula(coluna);
			if (c.vazia()) {
				return null;
			}
			BigDecimal valor = c.numero() != null ? semRuidoDoExcel(c.numero()) : lerDinheiro(c.texto());
			if (valor == null) {
				erro(coluna, "Não entendi o valor \"%s\". Use só números, como 150,00.".formatted(c.texto().strip()));
				return null;
			}
			if (valor.stripTrailingZeros().scale() > 2) {
				erro(coluna, "Use no máximo 2 casas depois da vírgula.");
				return null;
			}
			return valor.setScale(2);
		}
	}

	/**
	 * O Excel guarda número como ponto flutuante: 89,90 chega como 89.900000000000006. Se a diferença para o valor
	 * com centavos for só esse ruído, fica o valor com centavos; senão, volta como veio (e a regra das 2 casas
	 * recusa, como 10,555).
	 */
	static BigDecimal semRuidoDoExcel(BigDecimal numero) {
		BigDecimal comCentavos = numero.setScale(2, RoundingMode.HALF_UP);
		return numero.subtract(comCentavos).abs().compareTo(RUIDO_DO_EXCEL) < 0 ? comCentavos : numero;
	}

	/**
	 * "R$ 1.234,50" → 1234.50. Com vírgula, ela é a dos centavos e os pontos são de milhar. Sem vírgula, um ponto
	 * seguido de 1 ou 2 números é o dos centavos ("150.5"); seguido de 3, é de milhar ("1.500").
	 */
	static BigDecimal lerDinheiro(String texto) {
		String limpo = texto.replace("R$", "").replace(" ", "").replace(" ", "").strip();
		if (limpo.isEmpty() || !limpo.matches("-?[\\d.,]+")) {
			return null;
		}
		String numero;
		if (limpo.contains(",")) {
			if (limpo.indexOf(',') != limpo.lastIndexOf(',')) {
				return null;
			}
			numero = limpo.replace(".", "").replace(',', '.');
		} else if (limpo.matches("-?\\d+\\.\\d{1,2}")) {
			numero = limpo;
		} else {
			numero = limpo.replace(".", "");
		}
		try {
			return new BigDecimal(numero);
		} catch (NumberFormatException e) {
			return null;
		}
	}

	/** Os dois dígitos verificadores do CPF (módulo 11). Sequências como 111.111.111-11 não valem. */
	static boolean cpfValido(String cpf) {
		if (cpf.length() != 11 || cpf.chars().distinct().count() == 1) {
			return false;
		}
		for (int digito = 9; digito <= 10; digito++) {
			int soma = 0;
			for (int i = 0; i < digito; i++) {
				soma += (cpf.charAt(i) - '0') * (digito + 1 - i);
			}
			int esperado = (soma * 10) % 11 % 10;
			if (esperado != cpf.charAt(digito) - '0') {
				return false;
			}
		}
		return true;
	}

	// ---------------------------------------------------------------- 3. agrupar por cliente

	/** As linhas de uma mesma cliente. CPF, endereço e família podem vir em qualquer uma delas. */
	private static final class Agrupada {

		private final LinhaLida primeira;
		private String cpf;
		private String endereco;
		private String familia;
		private final List<CompraDoPapel> compras = new ArrayList<>();

		Agrupada(LinhaLida l) {
			this.primeira = l;
			this.cpf = l.cpf();
			this.endereco = l.endereco();
			this.familia = l.familia();
			compras.add(l.compra());
		}

		/** Junta mais uma linha; recusa se ela contradiz as anteriores (outro CPF, outra família). */
		boolean juntar(LinhaLida l, List<ErroDeLinha> erros) {
			if (l.cpf() != null && cpf != null && !cpf.equals(l.cpf())) {
				erros.add(new ErroDeLinha(l.numero(), Coluna.CPF.rotulo(), "Esta cliente está na linha %d com outro CPF."
						.formatted(primeira.numero())));
				return false;
			}
			if (l.familia() != null && familia != null && !Texto.paraBusca(familia).equals(Texto.paraBusca(l.familia()))) {
				erros.add(new ErroDeLinha(l.numero(), Coluna.FAMILIA.rotulo(),
						"Esta cliente está na linha %d em outra família (\"%s\").".formatted(primeira.numero(), familia)));
				return false;
			}
			cpf = cpf != null ? cpf : l.cpf();
			endereco = endereco != null ? endereco : l.endereco();
			familia = familia != null ? familia : l.familia();
			compras.add(l.compra());
			return true;
		}

		FichaDoPapel ficha() {
			return new FichaDoPapel(primeira.nome(), primeira.telefone(), cpf, endereco, familia, List.copyOf(compras));
		}
	}

}
