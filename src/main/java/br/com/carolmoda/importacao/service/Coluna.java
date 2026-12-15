package br.com.carolmoda.importacao.service;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import br.com.carolmoda.shared.util.Texto;

/**
 * Colunas da planilha "Crediários em papel". A ordem das colunas no arquivo não importa: cada uma é achada pelo
 * título, que pode vir com acento, asterisco ou uma observação entre parênteses ("Vencimento (só se for diferente)").
 */
enum Coluna {

	NOME("Nome", true, "nome", "nome da cliente", "cliente"),
	TELEFONE("Telefone", true, "telefone", "celular", "whatsapp", "fone"),
	CPF("CPF", false, "cpf"),
	ENDERECO("Endereço", false, "endereco"),
	FAMILIA("Família", false, "familia", "ficha da familia"),
	DATA_DA_COMPRA("Data da compra", true, "data da compra", "data", "comprou em"),
	DESCRICAO("O que comprou", false, "o que comprou", "descricao", "produtos"),
	VALOR_EM_ABERTO("Valor em aberto", true, "valor em aberto", "valor", "saldo", "deve"),
	VENCIMENTO("Vencimento", false, "vencimento");

	private final String rotulo;
	private final boolean obrigatoria;
	private final List<String> titulos;

	Coluna(String rotulo, boolean obrigatoria, String... titulos) {
		this.rotulo = rotulo;
		this.obrigatoria = obrigatoria;
		this.titulos = List.of(titulos);
	}

	/** Título como sai na planilha modelo: obrigatória com "*"; Vencimento com a observação. */
	String tituloNoModelo() {
		if (this == VENCIMENTO) {
			return "Vencimento (só se for diferente)";
		}
		return obrigatoria ? rotulo + "*" : rotulo;
	}

	String rotulo() {
		return rotulo;
	}

	boolean obrigatoria() {
		return obrigatoria;
	}

	/** "Valor em aberto*" e "VALOR EM ABERTO (R$)" viram "valor em aberto" e acham a coluna. */
	static Optional<Coluna> peloTitulo(String titulo) {
		String limpo = Texto.paraBusca(titulo.replaceAll("\\(.*?\\)", "").replace("*", "").replace(":", ""));
		return Stream.of(values()).filter(c -> c.titulos.contains(limpo)).findFirst();
	}

}
