package br.com.carolmoda.infra.dto;

import java.time.LocalDateTime;

/**
 * Configurações da loja (RF50, RF41).
 *
 * @param diasDeAntecedencia quantos dias antes do vencimento a parcela aparece como "a vencer" no painel
 * @param textoLembreteAVencer texto do lembrete por WhatsApp para parcela a vencer. Aceita {nome}, {valor},
 *                             {vencimento}, {loja} e {chavePix}
 * @param textoLembreteVencida texto do lembrete para parcela vencida, com as mesmas marcações
 * @param prazoTrocaDias       até quantos dias depois da compra dá para trocar ou devolver (RN22)
 * @param versao              versão das configurações; a tela devolve ao salvar, para não apagar a de outra pessoa
 */
public record ConfiguracaoDaLoja(String nomeDaLoja, String razaoSocial, String cnpj, String endereco,
		String telefone, String chavePix, int diasDeAntecedencia, String textoLembreteAVencer,
		String textoLembreteVencida, String rodapeDoComprovante, int prazoTrocaDias, LocalDateTime atualizadaEm,
		Long atualizadaPor, long versao) {
}
