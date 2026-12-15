package br.com.carolmoda.importacao.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

import org.dhatim.fastexcel.Workbook;
import org.dhatim.fastexcel.Worksheet;
import org.springframework.stereotype.Component;

/**
 * A planilha modelo para passar as fichas em papel (RF37), gerada aqui para baixar mesmo sem internet.
 * A primeira aba é a que se preenche (é a que a importação lê); a segunda explica cada coluna.
 */
@Component
public class PlanilhaModelo {

	public static final String NOME_DO_ARQUIVO = "crediarios-em-papel.xlsx";

	private static final int LINHAS_FORMATADAS = 500;

	private static final String[][] COMO_PREENCHER = {
			{ "Coluna", "Como preencher" },
			{ "Nome*", "Nome da cliente, como você quer achar ela no sistema." },
			{ "Telefone*", "Com DDD, do jeito que quiser: (79) 99812-4410 ou 79998124410." },
			{ "CPF", "Se tiver na ficha. Ajuda a não cadastrar a mesma cliente duas vezes." },
			{ "Endereço", "Se tiver na ficha." },
			{ "Família", "Nome da ficha da família (ex.: Família Santos). Quem tiver o mesmo nome fica na mesma ficha." },
			{ "Data da compra*", "Dia da compra, como 10/11/2026." },
			{ "O que comprou", "Se tiver anotado (ex.: 2 blusas e 1 short)." },
			{ "Valor em aberto*", "Quanto ela ainda deve desta compra. Compra já paga não precisa entrar." },
			{ "Vencimento", "Só se for diferente de um mês depois da compra. Em branco: um mês depois." },
			{ "", "" },
			{ "Uma linha por compra.", "A cliente com duas compras ocupa duas linhas, com o mesmo nome e telefone." },
			{ "Colunas com *", "São obrigatórias. As outras podem ficar em branco." },
			{ "Antes de importar", "O sistema confere tudo e mostra o que precisa corrigir. Nada é gravado até você confirmar." } };

	public byte[] gerar() {
		ByteArrayOutputStream saida = new ByteArrayOutputStream();
		try (Workbook pasta = new Workbook(saida, "Carol Moda", "1.0")) {
			Worksheet fichas = pasta.newWorksheet("Crediários em papel");
			Coluna[] colunas = Coluna.values();
			int[] larguras = { 30, 17, 16, 32, 20, 16, 30, 17, 18 };
			for (int i = 0; i < colunas.length; i++) {
				fichas.value(0, i, colunas[i].tituloNoModelo());
				fichas.style(0, i).bold().fillColor("F3EEE5").wrapText(true).set();
				fichas.width(i, larguras[i]);
			}
			// Telefone e CPF como texto (o Excel não some com zeros); datas e valores já formatados.
			fichas.range(1, Coluna.TELEFONE.ordinal(), LINHAS_FORMATADAS, Coluna.CPF.ordinal()).style().format("@").set();
			fichas.range(1, Coluna.DATA_DA_COMPRA.ordinal(), LINHAS_FORMATADAS, Coluna.DATA_DA_COMPRA.ordinal()).style()
					.format("dd/mm/yyyy").set();
			fichas.range(1, Coluna.VALOR_EM_ABERTO.ordinal(), LINHAS_FORMATADAS, Coluna.VALOR_EM_ABERTO.ordinal()).style()
					.format("#,##0.00").set();
			fichas.range(1, Coluna.VENCIMENTO.ordinal(), LINHAS_FORMATADAS, Coluna.VENCIMENTO.ordinal()).style()
					.format("dd/mm/yyyy").set();
			fichas.freezePane(0, 1);

			Worksheet ajuda = pasta.newWorksheet("Como preencher");
			for (int l = 0; l < COMO_PREENCHER.length; l++) {
				ajuda.value(l, 0, COMO_PREENCHER[l][0]);
				ajuda.value(l, 1, COMO_PREENCHER[l][1]);
			}
			ajuda.style(0, 0).bold().set();
			ajuda.style(0, 1).bold().set();
			ajuda.width(0, 22);
			ajuda.width(1, 95);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		return saida.toByteArray();
	}

}
