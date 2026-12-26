package br.com.carolmoda.crediario.casodeuso;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.crediario.dto.FamiliaResumo;
import br.com.carolmoda.crediario.dto.MembroDaFamilia;
import br.com.carolmoda.crediario.model.Cliente;
import br.com.carolmoda.crediario.model.Familia;
import br.com.carolmoda.crediario.service.ClienteService;
import br.com.carolmoda.crediario.service.CrediarioService;
import br.com.carolmoda.crediario.service.FamiliaService;
import br.com.carolmoda.shared.exception.RegraDeNegocioException;
import br.com.carolmoda.shared.util.Dinheiro;
import lombok.RequiredArgsConstructor;

/**
 * Fichas de família (RF46): junta a ficha ({@link FamiliaService}), os membros ({@link ClienteService}) e o que cada
 * um deve ({@link CrediarioService}). Cada operação é uma transação; a resposta já traz a ficha atualizada.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class FichasDeFamilia {

	private final FamiliaService familias;
	private final ClienteService clientes;
	private final CrediarioService crediario;

	@Transactional(readOnly = true)
	public List<FamiliaResumo> buscar(String termo) {
		return resumos(familias.buscar(termo));
	}

	@Transactional(readOnly = true)
	public FamiliaResumo obter(Long id) {
		return resumo(familias.buscarEntidade(id));
	}

	public FamiliaResumo criar(String nome, List<Long> idsDasClientes) {
		Familia familia = familias.criar(nome);
		if (idsDasClientes != null) {
			idsDasClientes.stream().distinct().forEach(id -> incluir(familia, id));
		}
		return resumo(familia);
	}

	public FamiliaResumo renomear(Long id, String nome) {
		return resumo(familias.renomear(id, nome));
	}

	public FamiliaResumo adicionar(Long familiaId, Long clienteId) {
		Familia familia = familias.buscarEntidade(familiaId);
		incluir(familia, clienteId);
		return resumo(familia);
	}

	/** Tira a cliente da ficha. As compras e a dívida dela continuam com ela. */
	public FamiliaResumo remover(Long familiaId, Long clienteId) {
		Familia familia = familias.buscarEntidade(familiaId);
		Cliente cliente = clientes.buscarEntidade(clienteId);
		if (!familiaId.equals(cliente.getFamiliaId())) {
			throw new RegraDeNegocioException("%s não faz parte desta família.".formatted(cliente.getNome()));
		}
		clientes.sairDaFamilia(clienteId);
		return resumo(familia);
	}

	/** Uma cliente fica em uma ficha só: para mudar de família, precisa sair da atual antes. */
	private void incluir(Familia familia, Long clienteId) {
		Cliente cliente = clientes.buscarEntidade(clienteId);
		if (familia.getId().equals(cliente.getFamiliaId())) {
			return;
		}
		if (cliente.getFamiliaId() != null) {
			Familia atual = familias.buscarEntidade(cliente.getFamiliaId());
			throw new RegraDeNegocioException("%s já faz parte da ficha \"%s\". Tire ela de lá antes."
					.formatted(cliente.getNome(), atual.getNome()));
		}
		clientes.entrarNaFamilia(clienteId, familia.getId());
	}

	private FamiliaResumo resumo(Familia familia) {
		return resumos(List.of(familia)).getFirst();
	}

	/** Fichas com os membros e o que cada um deve: três consultas para a lista toda, não três por família. */
	private List<FamiliaResumo> resumos(List<Familia> lista) {
		if (lista.isEmpty()) {
			return List.of();
		}
		List<Cliente> todas = clientes.dasFamilias(lista.stream().map(Familia::getId).toList());
		Map<Long, MembroDaFamilia> situacoes = crediario.situacoes(todas);
		Map<Long, List<MembroDaFamilia>> porFamilia = todas.stream().collect(Collectors.groupingBy(Cliente::getFamiliaId,
				Collectors.mapping(c -> situacoes.get(c.getId()), Collectors.toList())));
		return lista.stream().map(familia -> {
			List<MembroDaFamilia> membros = porFamilia.getOrDefault(familia.getId(), List.of());
			return new FamiliaResumo(familia.getId(), familia.getNome(), familia.getCriadaEm(),
					Dinheiro.somar(membros.stream().map(MembroDaFamilia::saldoDevedor).toList()),
					Dinheiro.somar(membros.stream().map(MembroDaFamilia::totalVencido).toList()), membros);
		}).toList();
	}

}
