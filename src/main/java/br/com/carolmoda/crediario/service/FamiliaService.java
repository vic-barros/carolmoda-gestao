package br.com.carolmoda.crediario.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.crediario.dto.FamiliaResumo;
import br.com.carolmoda.crediario.dto.MembroDaFamilia;
import br.com.carolmoda.crediario.model.Cliente;
import br.com.carolmoda.crediario.model.Familia;
import br.com.carolmoda.crediario.repository.ClienteRepository;
import br.com.carolmoda.crediario.repository.FamiliaRepository;
import br.com.carolmoda.seguranca.service.UsuarioAtual;
import br.com.carolmoda.shared.exception.RecursoNaoEncontradoException;
import br.com.carolmoda.shared.exception.RegraDeNegocioException;
import br.com.carolmoda.shared.util.Dinheiro;
import br.com.carolmoda.shared.util.Texto;
import lombok.RequiredArgsConstructor;

/**
 * Fichas de família do crediário: agrupam clientes da mesma família. Cada pessoa tem o próprio
 * cadastro, as próprias compras e a própria dívida; a ficha mostra o total da família.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class FamiliaService {

	private final FamiliaRepository familias;
	private final ClienteRepository clientes;
	private final CrediarioService crediario;
	private final UsuarioAtual usuarioAtual;

	@Transactional(readOnly = true)
	public List<FamiliaResumo> buscar(String termo) {
		return familias.buscar(Texto.paraBusca(termo)).stream().map(this::resumo).toList();
	}

	@Transactional(readOnly = true)
	public FamiliaResumo obter(Long id) {
		return resumo(buscarFamilia(id));
	}

	public FamiliaResumo criar(String nome, List<Long> idsDasClientes) {
		Familia familia = familias.save(new Familia(nome, usuarioAtual.obter().id()));
		if (idsDasClientes != null) {
			idsDasClientes.stream().distinct().forEach(id -> incluir(familia, id));
		}
		return resumo(familia);
	}

	public FamiliaResumo renomear(Long id, String nome) {
		Familia familia = buscarFamilia(id);
		familia.renomear(nome);
		return resumo(familia);
	}

	public FamiliaResumo adicionar(Long familiaId, Long clienteId) {
		Familia familia = buscarFamilia(familiaId);
		incluir(familia, clienteId);
		return resumo(familia);
	}

	/** Tira a cliente da ficha. As compras e a dívida dela continuam com ela. */
	public FamiliaResumo remover(Long familiaId, Long clienteId) {
		Familia familia = buscarFamilia(familiaId);
		Cliente cliente = buscarCliente(clienteId);
		if (!familiaId.equals(cliente.getFamiliaId())) {
			throw new RegraDeNegocioException("%s não faz parte desta família.".formatted(cliente.getNome()));
		}
		cliente.sairDaFamilia(usuarioAtual.obter().id());
		return resumo(familia);
	}

	private void incluir(Familia familia, Long clienteId) {
		Cliente cliente = buscarCliente(clienteId);
		if (familia.getId().equals(cliente.getFamiliaId())) {
			return;
		}
		if (cliente.getFamiliaId() != null) {
			Familia atual = buscarFamilia(cliente.getFamiliaId());
			throw new RegraDeNegocioException("%s já faz parte da ficha \"%s\". Tire ela de lá antes."
					.formatted(cliente.getNome(), atual.getNome()));
		}
		cliente.entrarNaFamilia(familia.getId(), usuarioAtual.obter().id());
	}

	private FamiliaResumo resumo(Familia familia) {
		List<MembroDaFamilia> membros = clientes.findByFamiliaIdOrderByNomeBusca(familia.getId()).stream()
				.map(crediario::situacaoNaFamilia).toList();
		return new FamiliaResumo(familia.getId(), familia.getNome(), familia.getCriadaEm(),
				Dinheiro.somar(membros.stream().map(MembroDaFamilia::saldoDevedor).toList()),
				Dinheiro.somar(membros.stream().map(MembroDaFamilia::totalVencido).toList()), membros);
	}

	private Familia buscarFamilia(Long id) {
		return familias.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Família não encontrada."));
	}

	private Cliente buscarCliente(Long id) {
		return clientes.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Cliente não encontrada."));
	}

}
