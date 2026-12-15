package br.com.carolmoda.crediario.dto;

/** O que a importação das fichas em papel gravou. */
public record GravacaoDoPapel(int clientesNovas, int clientesExistentes, int familiasNovas, int compras) {
}
