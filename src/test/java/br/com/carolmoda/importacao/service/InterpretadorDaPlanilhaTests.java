package br.com.carolmoda.importacao.service;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/** Conversões da planilha, sem banco. */
class InterpretadorDaPlanilhaTests {

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = {
			"R$ 1.234,50 | 1234.50",
			"1234,5      | 1234.5",
			"150.5       | 150.5",
			"150.50      | 150.50",
			"1.500       | 1500",
			"1.500.000   | 1500000",
			"80          | 80" })
	void entendeDinheiroDoJeitoQueSeDigita(String texto, BigDecimal esperado) {
		assertThat(InterpretadorDaPlanilha.lerDinheiro(texto)).isEqualByComparingTo(esperado);
	}

	@ParameterizedTest
	@CsvSource({ "cem", "'1,2,3'", "''", "12a" })
	void recusaDinheiroQueNaoEhNumero(String texto) {
		assertThat(InterpretadorDaPlanilha.lerDinheiro(texto)).isNull();
	}

	@Test
	void tiraORuidoDoPontoFlutuanteDoExcel() {
		assertThat(InterpretadorDaPlanilha.semRuidoDoExcel(new BigDecimal("89.900000000000006"))).isEqualTo("89.90");
		assertThat(InterpretadorDaPlanilha.semRuidoDoExcel(new BigDecimal("45.5"))).isEqualTo("45.50");
		assertThat(InterpretadorDaPlanilha.semRuidoDoExcel(new BigDecimal("10.555"))).isEqualTo("10.555");
	}

	@Test
	void confereOsDigitosDoCpf() {
		assertThat(InterpretadorDaPlanilha.cpfValido("52998224725")).isTrue();
		assertThat(InterpretadorDaPlanilha.cpfValido("11144477735")).isTrue();
		assertThat(InterpretadorDaPlanilha.cpfValido("12345678900")).isFalse();
		assertThat(InterpretadorDaPlanilha.cpfValido("11111111111")).isFalse();
		assertThat(InterpretadorDaPlanilha.cpfValido("5299822472")).isFalse();
	}

	@Test
	void achaColunaPeloTituloComAcentoAsteriscoEObservacao() {
		assertThat(Coluna.peloTitulo("Vencimento (só se for diferente)")).contains(Coluna.VENCIMENTO);
		assertThat(Coluna.peloTitulo("VALOR EM ABERTO*")).contains(Coluna.VALOR_EM_ABERTO);
		assertThat(Coluna.peloTitulo("Família")).contains(Coluna.FAMILIA);
		assertThat(Coluna.peloTitulo("Observações")).isEmpty();
	}

	@Test
	void csvSeparadoPorPontoEVirgulaOuVirgula() {
		assertThat(LeitorDePlanilha.separador("Nome;Telefone;Valor\nAna;1;2,50")).isEqualTo(';');
		assertThat(LeitorDePlanilha.separador("Nome,Telefone,Valor\n")).isEqualTo(',');
	}

}
