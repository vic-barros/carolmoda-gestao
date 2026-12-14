package br.com.carolmoda.crediario.dto;

import br.com.carolmoda.shared.dto.Pagina;

/**
 * Tela de clientes (RF45): a página buscada e os totais do topo.
 *
 * @param ativas   clientes ativas cadastradas
 * @param comSaldo clientes que devem alguma coisa no crediário
 */
public record ListaDeClientes(long ativas, long comSaldo, Pagina<ClienteNaLista> clientes) {
}
