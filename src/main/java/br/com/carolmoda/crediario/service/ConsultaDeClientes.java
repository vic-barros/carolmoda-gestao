package br.com.carolmoda.crediario.service;

import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.crediario.dto.ClienteNaLista;
import br.com.carolmoda.crediario.dto.ListaDeClientes;
import br.com.carolmoda.crediario.dto.MembroDaFamilia;
import br.com.carolmoda.crediario.model.Cliente;
import br.com.carolmoda.shared.dto.Pagina;
import lombok.RequiredArgsConstructor;

/**
 * Lista da tela de clientes: a busca do cadastro com a família, o saldo e o vencido de cada uma, e os totais do topo.
 * Só leitura; cada parte vem do seu dono, em lote.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ConsultaDeClientes {

	private final ClienteService clientes;
	private final FamiliaService familias;
	private final CrediarioService crediario;
	private final ConsultaDoCrediario consulta;

	public ListaDeClientes listar(String termo, boolean incluirInativas, int pagina, int tamanho) {
		var encontradas = clientes.pagina(termo, incluirInativas, pagina, tamanho);
		Map<Long, String> nomesDasFamilias = familias.nomes(
				encontradas.stream().map(Cliente::getFamiliaId).filter(Objects::nonNull).toList());
		Map<Long, MembroDaFamilia> situacoes = crediario.situacoes(encontradas.getContent());
		Function<Cliente, ClienteNaLista> naLista = c -> {
			var situacao = situacoes.get(c.getId());
			return new ClienteNaLista(situacao.cliente(), nomesDasFamilias.get(c.getFamiliaId()),
					situacao.saldoDevedor(), situacao.totalVencido());
		};
		return new ListaDeClientes(clientes.quantidadeDeAtivas(), consulta.contasAReceber().clientesDevendo(),
				Pagina.de(encontradas, naLista));
	}

}
