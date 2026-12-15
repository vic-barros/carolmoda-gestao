package br.com.carolmoda.importacao.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import org.dhatim.fastexcel.reader.Cell;
import org.dhatim.fastexcel.reader.CellType;
import org.dhatim.fastexcel.reader.ExcelReaderException;
import org.dhatim.fastexcel.reader.ReadableWorkbook;
import org.dhatim.fastexcel.reader.Row;
import org.springframework.stereotype.Component;

import br.com.carolmoda.shared.exception.RegraDeNegocioException;

/**
 * Primeira etapa da importação: transforma os bytes do arquivo em linhas de células, sem entender o que elas
 * significam. Aceita Excel (.xlsx, como a planilha modelo é baixada) e CSV (separado por ";" ou ",").
 * <p>
 * Uma célula pode chegar como texto ou como número: no Excel, datas e valores costumam ser números, e quem
 * decide o que o número quer dizer é o {@link InterpretadorDaPlanilha}, que sabe de qual coluna ela é.
 */
@Component
class LeitorDePlanilha {

	static final int MAXIMO_DE_LINHAS = 3000;

	/** Uma célula: ou {@code texto} ou {@code numero} (os dois nulos = vazia). */
	record Celula(String texto, BigDecimal numero) {

		static final Celula VAZIA = new Celula(null, null);

		boolean vazia() {
			return numero == null && (texto == null || texto.isBlank());
		}
	}

	/** Uma linha do arquivo, com o número que ela tem no Excel (a primeira é 1). */
	record LinhaCrua(int numero, List<Celula> celulas) {

		Celula celula(int coluna) {
			return coluna < celulas.size() ? celulas.get(coluna) : Celula.VAZIA;
		}

		boolean vazia() {
			return celulas.stream().allMatch(Celula::vazia);
		}
	}

	List<LinhaCrua> ler(byte[] bytes) {
		if (bytes.length == 0) {
			throw new RegraDeNegocioException("O arquivo está vazio.");
		}
		byte[] inicio = Arrays.copyOf(bytes, Math.min(bytes.length, 8));
		if (ReadableWorkbook.isOOXMLZipHeader(inicio)) {
			return lerExcel(bytes);
		}
		if (ReadableWorkbook.isOLE2Header(inicio)) {
			throw new RegraDeNegocioException(
					"Este é um arquivo do Excel antigo (.xls). No Excel, use Salvar como → Pasta de Trabalho do Excel (.xlsx).");
		}
		return lerCsv(bytes);
	}

	// ---------------------------------------------------------------- Excel

	private List<LinhaCrua> lerExcel(byte[] bytes) {
		try (ReadableWorkbook planilha = new ReadableWorkbook(new ByteArrayInputStream(bytes));
				Stream<Row> linhas = planilha.getFirstSheet().openStream()) {
			List<LinhaCrua> resultado = new ArrayList<>();
			linhas.forEach(row -> {
				if (resultado.size() >= MAXIMO_DE_LINHAS) {
					throw muitasLinhas();
				}
				List<Celula> celulas = new ArrayList<>();
				for (int i = 0; i < row.getCellCount(); i++) {
					celulas.add(celula(row.getCell(i)));
				}
				resultado.add(new LinhaCrua(row.getRowNum(), celulas));
			});
			return resultado;
		} catch (IOException | ExcelReaderException e) {
			throw new RegraDeNegocioException("Não foi possível ler a planilha. Confira se o arquivo é .xlsx e não está corrompido.");
		}
	}

	private static Celula celula(Cell c) {
		if (c == null) {
			return Celula.VAZIA;
		}
		CellType tipo = c.getType();
		if (tipo == CellType.NUMBER) {
			return new Celula(null, c.asNumber());
		}
		if (tipo == CellType.STRING) {
			return new Celula(c.asString(), null);
		}
		if (tipo == CellType.FORMULA) {
			// Fórmula: vale o resultado que o Excel guardou ("raw value").
			String bruto = c.getRawValue();
			if (bruto == null) {
				return Celula.VAZIA;
			}
			try {
				return new Celula(null, new BigDecimal(bruto));
			} catch (NumberFormatException e) {
				return new Celula(bruto, null);
			}
		}
		if (tipo == CellType.BOOLEAN) {
			return new Celula(c.getText(), null);
		}
		return Celula.VAZIA;
	}

	// ---------------------------------------------------------------- CSV

	private List<LinhaCrua> lerCsv(byte[] bytes) {
		String texto = decodificar(bytes);
		char separador = separador(texto);
		List<LinhaCrua> resultado = new ArrayList<>();
		List<Celula> celulas = new ArrayList<>();
		StringBuilder atual = new StringBuilder();
		boolean entreAspas = false;
		int numero = 1;
		int numeroDaLinhaAtual = 1;
		for (int i = 0; i < texto.length(); i++) {
			char ch = texto.charAt(i);
			if (entreAspas) {
				if (ch == '"') {
					if (i + 1 < texto.length() && texto.charAt(i + 1) == '"') {
						atual.append('"'); // "" dentro de aspas é uma aspa
						i++;
					} else {
						entreAspas = false;
					}
				} else {
					if (ch == '\n') {
						numero++;
					}
					atual.append(ch);
				}
			} else if (ch == '"') {
				entreAspas = true;
			} else if (ch == separador) {
				celulas.add(new Celula(atual.toString(), null));
				atual.setLength(0);
			} else if (ch == '\n' || ch == '\r') {
				if (ch == '\r' && i + 1 < texto.length() && texto.charAt(i + 1) == '\n') {
					i++;
				}
				celulas.add(new Celula(atual.toString(), null));
				atual.setLength(0);
				resultado.add(new LinhaCrua(numeroDaLinhaAtual, celulas));
				if (resultado.size() > MAXIMO_DE_LINHAS) {
					throw muitasLinhas();
				}
				celulas = new ArrayList<>();
				numero++;
				numeroDaLinhaAtual = numero;
			} else {
				atual.append(ch);
			}
		}
		if (atual.length() > 0 || !celulas.isEmpty()) {
			celulas.add(new Celula(atual.toString(), null));
			resultado.add(new LinhaCrua(numeroDaLinhaAtual, celulas));
		}
		return resultado;
	}

	/**
	 * O Excel em português salva CSV em Windows-1252, não em UTF-8. Tenta UTF-8 primeiro (sem deixar passar
	 * caractere inválido) e, se não for, lê como Windows-1252: assim "Conceição" chega certo nos dois casos.
	 */
	static String decodificar(byte[] bytes) {
		int inicio = bytes.length >= 3 && (bytes[0] & 0xFF) == 0xEF && (bytes[1] & 0xFF) == 0xBB
				&& (bytes[2] & 0xFF) == 0xBF ? 3 : 0; // marca de UTF-8 (BOM)
		ByteBuffer conteudo = ByteBuffer.wrap(bytes, inicio, bytes.length - inicio);
		try {
			return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
					.onUnmappableCharacter(CodingErrorAction.REPORT).decode(conteudo).toString();
		} catch (CharacterCodingException e) {
			return new String(bytes, inicio, bytes.length - inicio, Charset.forName("windows-1252"));
		}
	}

	/** O Excel brasileiro separa com ";" (a vírgula é dos centavos); outros programas, com ",". */
	static char separador(String texto) {
		int fim = texto.indexOf('\n');
		String primeira = fim < 0 ? texto : texto.substring(0, fim);
		long pontoEVirgula = primeira.chars().filter(c -> c == ';').count();
		long virgula = primeira.chars().filter(c -> c == ',').count();
		long tab = primeira.chars().filter(c -> c == '\t').count();
		if (tab > pontoEVirgula && tab > virgula) {
			return '\t';
		}
		return pontoEVirgula >= virgula ? ';' : ',';
	}

	private static RegraDeNegocioException muitasLinhas() {
		return new RegraDeNegocioException(
				"A planilha tem mais de %d linhas. Divida em arquivos menores.".formatted(MAXIMO_DE_LINHAS));
	}

}
