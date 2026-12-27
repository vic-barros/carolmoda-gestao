package br.com.carolmoda.relatorios.service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import org.dhatim.fastexcel.Workbook;
import org.dhatim.fastexcel.Worksheet;
import org.openpdf.text.Chunk;
import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.ColumnText;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfPageEventHelper;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import br.com.carolmoda.caixa.dto.DestinoDoDinheiro;
import br.com.carolmoda.caixa.dto.FormaDePagamento;
import br.com.carolmoda.infra.dto.DadosDaLoja;
import br.com.carolmoda.infra.service.ConfiguracaoService;
import br.com.carolmoda.relatorios.dto.DiaDoMovimento;
import br.com.carolmoda.relatorios.dto.LancamentoDoMovimento;
import br.com.carolmoda.relatorios.dto.LinhaDoMovimento;
import br.com.carolmoda.relatorios.dto.MovimentoDetalhado;
import br.com.carolmoda.relatorios.dto.MovimentoFinanceiro;
import br.com.carolmoda.relatorios.dto.TotalNoDestino;
import br.com.carolmoda.seguranca.service.UsuarioAtual;
import br.com.carolmoda.shared.util.Dinheiro;
import lombok.RequiredArgsConstructor;

/**
 * Exporta o movimento (RF32) em PDF e Excel: cada dia com o quadro de totais e a lista de lançamentos,
 * e o total do período no final.
 */
@Service
@RequiredArgsConstructor
public class ExportacaoDoMovimento {

	private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
	private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
	private static final DateTimeFormatter DIA_DA_SEMANA = DateTimeFormatter.ofPattern("EEEE, dd/MM/yyyy", PT_BR);
	private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
	private static final DateTimeFormatter EMISSAO = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm");
	private static final String FORMATO_REAIS = "\"R$\" #,##0.00;[Red]-\"R$\" #,##0.00";

	private static final Color TEXTO = new Color(0x2A, 0x22, 0x1A);
	private static final Color SUAVE = new Color(0x6B, 0x5F, 0x50);
	private static final Color FUNDO = new Color(0xF3, 0xEE, 0xE5);
	private static final Color BORDA = new Color(0xE5, 0xDC, 0xCB);
	private static final Color VERMELHO = new Color(0x8E, 0x1E, 0x25);

	private static final Font TITULO = new Font(Font.HELVETICA, 15, Font.BOLD, TEXTO);
	private static final Font SUBTITULO = new Font(Font.HELVETICA, 9, Font.NORMAL, SUAVE);
	private static final Font DIA = new Font(Font.HELVETICA, 12, Font.BOLD, TEXTO);
	private static final Font NORMAL = new Font(Font.HELVETICA, 8.5f, Font.NORMAL, TEXTO);
	private static final Font NEGRITO = new Font(Font.HELVETICA, 8.5f, Font.BOLD, TEXTO);
	private static final Font CABECALHO = new Font(Font.HELVETICA, 7.5f, Font.BOLD, SUAVE);
	private static final Font OBSERVACAO = new Font(Font.HELVETICA, 7.5f, Font.ITALIC, SUAVE);
	private static final Font SAIDA = new Font(Font.HELVETICA, 8.5f, Font.NORMAL, VERMELHO);

	private final ConfiguracaoService configuracoes;
	private final UsuarioAtual usuarioAtual;

	private final Clock relogio;

	/** Nome do arquivo: "movimento-2026-12-14" ou "movimento-2026-12-01-a-2026-12-14". */
	public static String nomeDoArquivo(LocalDate de, LocalDate ate, String extensao) {
		return "movimento-" + de + (de.equals(ate) ? "" : "-a-" + ate) + "." + extensao;
	}

	// ------------------------------------------------------------------ PDF

	public byte[] pdf(MovimentoDetalhado movimento) {
		DadosDaLoja loja = configuracoes.dadosDaLoja();
		ByteArrayOutputStream saida = new ByteArrayOutputStream();
		Document documento = new Document(PageSize.A4, 36, 36, 36, 42);
		PdfWriter escritor = PdfWriter.getInstance(documento, saida);
		escritor.setPageEvent(new Rodape(loja.nomeDaLoja() + " · Movimento " + periodo(movimento)));
		documento.addTitle("Movimento " + periodo(movimento));
		documento.open();

		documento.add(new Paragraph(loja.nomeDaLoja() + " · Movimento do caixa", TITULO));
		Paragraph sub = new Paragraph("%s · emitido em %s por %s".formatted(periodo(movimento),
				LocalDateTime.now(relogio).format(EMISSAO), usuarioAtual.obter().nome()), SUBTITULO);
		sub.setSpacingAfter(10);
		documento.add(sub);

		if (movimento.dias().isEmpty()) {
			documento.add(new Paragraph("Nenhum lançamento no período.", NORMAL));
		}
		for (int i = 0; i < movimento.dias().size(); i++) {
			DiaDoMovimento dia = movimento.dias().get(i);
			if (i > 0) {
				documento.newPage();
			}
			Paragraph titulo = new Paragraph(maiuscula(dia.data().format(DIA_DA_SEMANA)), DIA);
			titulo.setSpacingAfter(6);
			documento.add(titulo);
			documento.add(quadro(dia.resumo()));
			documento.add(lancamentos(dia.lancamentos()));
		}
		if (movimento.dias().size() > 1) {
			documento.newPage();
			Paragraph titulo = new Paragraph("Total do período · " + periodo(movimento), DIA);
			titulo.setSpacingAfter(6);
			documento.add(titulo);
			documento.add(quadro(movimento.periodo()));
		}
		documento.close();
		return saida.toByteArray();
	}

	/** Quadro de totais: entradas e saídas por forma, total, saldo, por destino e o vendido a prazo. */
	private static PdfPTable quadro(MovimentoFinanceiro m) {
		PdfPTable t = tabela(new float[] { 6, 1.2f, 2 });
		titulos(t, "Entradas", "Qtd.", "Valor");
		m.entradas().forEach(l -> linhaDoQuadro(t, l, NORMAL));
		if (m.entradas().isEmpty()) {
			celulas(t, NORMAL, "Nenhuma entrada", "", "");
		}
		totalDoQuadro(t, "Total de entradas", m.totalEntradas());
		titulos(t, "Saídas", "", "");
		m.saidas().forEach(l -> linhaDoQuadro(t, l, SAIDA));
		if (m.saidas().isEmpty()) {
			celulas(t, NORMAL, "Nenhuma saída", "", "");
		}
		totalDoQuadro(t, "Total de saídas", m.totalSaidas());
		totalDoQuadro(t, "Saldo (entradas − saídas)", m.saldo());
		for (TotalNoDestino d : m.porDestino()) {
			celulas(t, NORMAL, "  " + destino(d.destino()) + ": entrou %s, saiu %s".formatted(
					Dinheiro.formatar(d.entradas()), Dinheiro.formatar(d.saidas())), "", Dinheiro.formatar(d.saldo()));
		}
		celulas(t, OBSERVACAO, "O saldo de cada lugar não conta o troco inicial do caixa.", "", "");
		celulas(t, OBSERVACAO, "Vendido no crediário (a prazo, não entra no caixa)", "", Dinheiro.formatar(m.vendidoNoCrediario()));
		t.setSpacingAfter(10);
		return t;
	}

	private static PdfPTable lancamentos(List<LancamentoDoMovimento> lista) {
		PdfPTable t = tabela(new float[] { 0.8f, 2.1f, 3.9f, 1.8f, 1.6f, 1.6f, 1.6f, 1.6f });
		titulos(t, "Hora", "Lançamento", "Detalhe", "Forma", "Entrada", "Saída", "A prazo", "Por");
		t.setHeaderRows(1);
		for (LancamentoDoMovimento l : lista) {
			Phrase detalhe = new Phrase(l.detalhe() == null ? "" : l.detalhe(), NORMAL);
			if (l.observacao() != null) {
				detalhe.add(new Chunk((l.detalhe() == null ? "" : "\n") + l.observacao(), OBSERVACAO));
			}
			t.addCell(celula(new Phrase(l.em().format(HORA), NORMAL), Element.ALIGN_LEFT));
			t.addCell(celula(new Phrase(l.tipo(), NORMAL), Element.ALIGN_LEFT));
			t.addCell(celula(detalhe, Element.ALIGN_LEFT));
			t.addCell(celula(new Phrase(forma(l.forma()), NORMAL), Element.ALIGN_LEFT));
			t.addCell(celula(new Phrase(reais(l.entrada()), NORMAL), Element.ALIGN_RIGHT));
			t.addCell(celula(new Phrase(reais(l.saida()), SAIDA), Element.ALIGN_RIGHT));
			t.addCell(celula(new Phrase(reais(l.aPrazo()), NORMAL), Element.ALIGN_RIGHT));
			PdfPCell por = celula(new Phrase(l.por(), NORMAL), Element.ALIGN_LEFT);
			por.setPaddingLeft(8);
			t.addCell(por);
		}
		return t;
	}

	private static PdfPTable tabela(float[] larguras) {
		PdfPTable t = new PdfPTable(larguras);
		t.setWidthPercentage(100);
		t.setSplitLate(false);
		return t;
	}

	private static void titulos(PdfPTable t, String... textos) {
		for (int i = 0; i < textos.length; i++) {
			PdfPCell c = celula(new Phrase(textos[i].toUpperCase(PT_BR), CABECALHO),
					i == 0 || textos.length > 3 && i < 4 || i == textos.length - 1 && textos.length > 3
							? Element.ALIGN_LEFT : Element.ALIGN_RIGHT);
			c.setBackgroundColor(FUNDO);
			if (textos.length > 3 && i == textos.length - 1) {
				c.setPaddingLeft(8);
			}
			t.addCell(c);
		}
	}

	private static void linhaDoQuadro(PdfPTable t, LinhaDoMovimento l, Font fonte) {
		celulas(t, fonte, l.descricao(), String.valueOf(l.quantidade()), Dinheiro.formatar(l.valor()));
	}

	private static void totalDoQuadro(PdfPTable t, String nome, BigDecimal valor) {
		celulas(t, NEGRITO, nome, "", Dinheiro.formatar(valor));
	}

	private static void celulas(PdfPTable t, Font fonte, String... textos) {
		for (int i = 0; i < textos.length; i++) {
			t.addCell(celula(new Phrase(textos[i], fonte), i == 0 ? Element.ALIGN_LEFT : Element.ALIGN_RIGHT));
		}
	}

	private static PdfPCell celula(Phrase conteudo, int alinhamento) {
		PdfPCell c = new PdfPCell(conteudo);
		c.setHorizontalAlignment(alinhamento);
		c.setBorder(Rectangle.BOTTOM);
		c.setBorderColor(BORDA);
		c.setPaddingTop(3);
		c.setPaddingBottom(4);
		return c;
	}

	/** Página e o nome do relatório no pé de cada página. */
	private static final class Rodape extends PdfPageEventHelper {
		private final String texto;

		Rodape(String texto) {
			this.texto = texto;
		}

		@Override
		public void onEndPage(PdfWriter escritor, Document documento) {
			ColumnText.showTextAligned(escritor.getDirectContent(), Element.ALIGN_LEFT, new Phrase(texto, OBSERVACAO),
					documento.left(), documento.bottom() - 18, 0);
			ColumnText.showTextAligned(escritor.getDirectContent(), Element.ALIGN_RIGHT,
					new Phrase("Página " + escritor.getPageNumber(), OBSERVACAO), documento.right(), documento.bottom() - 18, 0);
		}
	}

	// ------------------------------------------------------------------ Excel

	/**
	 * Planilha com duas abas: "Resumo por dia" (uma linha por dia e o total do período) e "Lançamentos"
	 * (uma linha por lançamento, com a data, para filtrar e somar no Excel).
	 */
	public byte[] excel(MovimentoDetalhado movimento) {
		ByteArrayOutputStream saida = new ByteArrayOutputStream();
		try (Workbook pasta = new Workbook(saida, "Carol Moda", "1.0")) {
			Worksheet resumo = pasta.newWorksheet("Resumo por dia");
			String[] colunas = { "Data", "Vendas", "Pagamentos de crediário", "Suprimentos", "Total de entradas",
					"Sangrias", "Estornos", "Devoluções em dinheiro", "Total de saídas", "Saldo", "Vendido a prazo" };
			cabecalho(resumo, colunas);
			int linha = 1;
			for (DiaDoMovimento dia : movimento.dias()) {
				resumo.value(linha, 0, dia.data());
				resumo.style(linha, 0).format("dd/mm/yyyy").set();
				valoresDoResumo(resumo, linha, dia.resumo(), false);
				linha++;
			}
			resumo.value(linha, 0, "Total do período");
			resumo.style(linha, 0).bold().set();
			valoresDoResumo(resumo, linha, movimento.periodo(), true);
			larguras(resumo, 16, 14, 22, 14, 18, 14, 14, 20, 16, 14, 16);
			resumo.freezePane(1, 1);

			Worksheet lista = pasta.newWorksheet("Lançamentos");
			cabecalho(lista, "Data", "Hora", "Lançamento", "Detalhe", "Forma", "Entrada", "Saída", "A prazo", "Por",
					"Observação");
			linha = 1;
			for (DiaDoMovimento dia : movimento.dias()) {
				for (LancamentoDoMovimento l : dia.lancamentos()) {
					lista.value(linha, 0, l.em().toLocalDate());
					lista.style(linha, 0).format("dd/mm/yyyy").set();
					lista.value(linha, 1, l.em().format(HORA));
					lista.value(linha, 2, l.tipo());
					lista.value(linha, 3, l.detalhe());
					lista.value(linha, 4, forma(l.forma()));
					numero(lista, linha, 5, l.entrada());
					numero(lista, linha, 6, l.saida());
					numero(lista, linha, 7, l.aPrazo());
					lista.value(linha, 8, l.por());
					lista.value(linha, 9, l.observacao());
					linha++;
				}
			}
			larguras(lista, 12, 8, 22, 40, 18, 13, 13, 13, 12, 36);
			lista.freezePane(0, 1);
		}
		catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		return saida.toByteArray();
	}

	private static void valoresDoResumo(Worksheet aba, int linha, MovimentoFinanceiro m, boolean negrito) {
		BigDecimal[] valores = { somar(m.entradas(), "VENDA"), somar(m.entradas(), "RECEBIMENTO_CREDIARIO"),
				somar(m.entradas(), "SUPRIMENTO"), m.totalEntradas(), somar(m.saidas(), "SANGRIA"),
				somar(m.saidas(), "ESTORNO_DE_RECEBIMENTO"), somar(m.saidas(), "DEVOLUCAO"), m.totalSaidas(), m.saldo(),
				m.vendidoNoCrediario() };
		for (int i = 0; i < valores.length; i++) {
			aba.value(linha, i + 1, valores[i]);
			var estilo = aba.style(linha, i + 1).format(FORMATO_REAIS);
			(negrito ? estilo.bold() : estilo).set();
		}
	}

	private static BigDecimal somar(List<LinhaDoMovimento> linhas, String tipo) {
		return Dinheiro.somar(linhas.stream().filter(l -> l.tipo().equals(tipo)).map(LinhaDoMovimento::valor).toList());
	}

	private static void cabecalho(Worksheet aba, String... titulos) {
		for (int i = 0; i < titulos.length; i++) {
			aba.value(0, i, titulos[i]);
			aba.style(0, i).bold().fillColor("F3EEE5").set();
		}
	}

	private static void numero(Worksheet aba, int linha, int coluna, BigDecimal valor) {
		if (valor != null) {
			aba.value(linha, coluna, valor);
			aba.style(linha, coluna).format(FORMATO_REAIS).set();
		}
	}

	private static void larguras(Worksheet aba, int... larguras) {
		for (int i = 0; i < larguras.length; i++) {
			aba.width(i, larguras[i]);
		}
	}

	// ------------------------------------------------------------------ textos

	private static String periodo(MovimentoDetalhado m) {
		return m.de().equals(m.ate()) ? m.de().format(DATA) : m.de().format(DATA) + " a " + m.ate().format(DATA);
	}

	private static String reais(BigDecimal valor) {
		return valor == null ? "" : Dinheiro.formatar(valor);
	}

	private static String forma(FormaDePagamento forma) {
		return forma == null ? "Dinheiro (gaveta)" : forma.descricao();
	}

	private static String destino(DestinoDoDinheiro destino) {
		return switch (destino) {
			case GAVETA -> "Gaveta";
			case MAQUINETA -> "Maquineta";
			case CONTA_CNPJ -> "Conta do CNPJ";
		};
	}

	private static String maiuscula(String texto) {
		return texto.substring(0, 1).toUpperCase(PT_BR) + texto.substring(1);
	}

}
