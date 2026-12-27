package br.com.carolmoda.crediario.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.crediario.dto.ClienteResumo;
import br.com.carolmoda.crediario.dto.NovosDadosDaCliente;
import br.com.carolmoda.crediario.model.Cliente.DadosDaCliente;
import br.com.carolmoda.crediario.model.Cliente;
import br.com.carolmoda.crediario.repository.ClienteRepository;
import br.com.carolmoda.seguranca.service.UsuarioAtual;
import br.com.carolmoda.shared.dto.Pagina;
import br.com.carolmoda.shared.exception.ConflitoDeEdicaoException;
import br.com.carolmoda.shared.exception.RecursoNaoEncontradoException;
import br.com.carolmoda.shared.exception.RegraDeNegocioException;
import br.com.carolmoda.shared.util.Texto;
import lombok.RequiredArgsConstructor;

/**
 * Cadastro de clientes (RF45, RN19). Único dono do {@link ClienteRepository}: quem precisa de uma cliente pede aqui,
 * e as regras do cadastro (cliente ativa, CPF único, telefone com DDD) ficam num lugar só.
 * <p>
 * Os métodos que devolvem a entidade {@link Cliente} servem aos casos de uso e consultas deste módulo, dentro da
 * mesma transação. Outros módulos recebem {@link ClienteResumo}.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class ClienteService {

	public static final int TAMANHO_MAXIMO_PAGINA = 100;

	private final ClienteRepository clientes;
	private final UsuarioAtual usuarioAtual;

	private final Clock relogio;

	@Transactional(readOnly = true)
	public Pagina<ClienteResumo> buscar(String termo, boolean incluirInativas, int pagina, int tamanho) {
		return Pagina.de(pagina(termo, incluirInativas, pagina, tamanho), ClienteService::resumo);
	}

	/** Busca por nome (sem precisar de acento), CPF ou telefone, em ordem alfabética. */
	@Transactional(readOnly = true)
	public Page<Cliente> pagina(String termo, boolean incluirInativas, int pagina, int tamanho) {
		PageRequest paginacao = PageRequest.of(Math.max(pagina, 0), Math.clamp(tamanho, 1, TAMANHO_MAXIMO_PAGINA),
				Sort.by("nomeBusca"));
		return clientes.buscar(Texto.paraBusca(termo), Texto.somenteDigitos(termo), incluirInativas, paginacao);
	}

	@Transactional(readOnly = true)
	public long quantidadeDeAtivas() {
		return clientes.countByAtivoTrue();
	}

	@Transactional(readOnly = true)
	public ClienteResumo obter(Long id) {
		return resumo(buscarEntidade(id));
	}

	@Transactional(readOnly = true)
	public Cliente buscarEntidade(Long id) {
		return clientes.findById(id)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Cliente não encontrada."));
	}

	/** Garante que a cliente existe e está ativa, para ser vinculada a uma venda ou receber crédito. */
	@Transactional(readOnly = true)
	public void exigirAtiva(Long id) {
		if (!buscarEntidade(id).isAtivo()) {
			throw new RegraDeNegocioException("Esta cliente está inativa. Reative o cadastro para vender para ela.");
		}
	}

	/** Várias clientes de uma vez, pelo id (uma consulta para a lista toda). */
	@Transactional(readOnly = true)
	public Map<Long, Cliente> porIds(Collection<Long> ids) {
		return clientes.findAllById(ids.stream().distinct().toList()).stream()
				.collect(Collectors.toMap(Cliente::getId, Function.identity()));
	}

	/** Nome de cada cliente pelo id. */
	@Transactional(readOnly = true)
	public Map<Long, String> nomes(Collection<Long> ids) {
		return porIds(ids).values().stream().collect(Collectors.toMap(Cliente::getId, Cliente::getNome));
	}

	/** Membros de várias fichas de família, em ordem alfabética. */
	@Transactional(readOnly = true)
	public List<Cliente> dasFamilias(Collection<Long> familiaIds) {
		return clientes.findByFamiliaIdInOrderByNomeBusca(familiaIds);
	}

	@Transactional(readOnly = true)
	public Optional<Cliente> porCpf(String cpf) {
		return clientes.findByCpf(cpf);
	}

	@Transactional(readOnly = true)
	public List<Cliente> porTelefone(String telefone) {
		return clientes.findByTelefone(telefone);
	}

	public ClienteResumo cadastrar(NovosDadosDaCliente dados) {
		DadosDaCliente normalizados = normalizar(dados);
		if (normalizados.cpf() != null && clientes.existsByCpf(normalizados.cpf())) {
			throw new RegraDeNegocioException("Já existe uma cliente cadastrada com este CPF.");
		}
		return resumo(clientes.save(new Cliente(normalizados, usuarioAtual.obter().id(), LocalDateTime.now(relogio))));
	}

	/** Cliente nova vinda das fichas em papel, com os dados já conferidos pela importação. */
	public Cliente cadastrarDoPapel(DadosDaCliente dados) {
		return clientes.save(new Cliente(dados, usuarioAtual.obter().id(), LocalDateTime.now(relogio)));
	}

	public ClienteResumo atualizar(Long id, NovosDadosDaCliente dados) {
		Cliente cliente = buscarEntidade(id);
		DadosDaCliente normalizados = normalizar(dados);
		if (normalizados.cpf() != null && clientes.existsByCpfAndIdNot(normalizados.cpf(), id)) {
			throw new RegraDeNegocioException("Já existe outra cliente cadastrada com este CPF.");
		}
		ConflitoDeEdicaoException.conferir(dados.versao(), cliente.getVersao());
		cliente.atualizar(normalizados, usuarioAtual.obter().id(), LocalDateTime.now(relogio));
		clientes.flush();
		return resumo(cliente);
	}

	/**
	 * Inativa a cliente: ela some da busca padrão, mas o histórico fica guardado. A regra de não inativar quem
	 * deve no crediário (RN19) é conferida pelo caso de uso {@code InativarCliente}, que chama este método.
	 */
	public void inativar(Long id) {
		buscarEntidade(id).inativar(usuarioAtual.obter().id(), LocalDateTime.now(relogio));
		clientes.flush();
	}

	public void reativar(Long id) {
		buscarEntidade(id).reativar(usuarioAtual.obter().id(), LocalDateTime.now(relogio));
		clientes.flush();
	}

	public void entrarNaFamilia(Long clienteId, Long familiaId) {
		buscarEntidade(clienteId).entrarNaFamilia(familiaId, usuarioAtual.obter().id(), LocalDateTime.now(relogio));
		clientes.flush();
	}

	public void sairDaFamilia(Long clienteId) {
		buscarEntidade(clienteId).sairDaFamilia(usuarioAtual.obter().id(), LocalDateTime.now(relogio));
		clientes.flush();
	}

	private static DadosDaCliente normalizar(NovosDadosDaCliente dados) {
		String cpf = Texto.vazioComoNulo(Texto.somenteDigitos(dados.cpf()));
		String telefone = Texto.somenteDigitos(dados.telefone());
		if (telefone.length() < 10 || telefone.length() > 11) {
			throw new RegraDeNegocioException("Informe o telefone com DDD, por exemplo (79) 99812-4410.");
		}
		return new DadosDaCliente(dados.nome(), cpf, telefone, Texto.vazioComoNulo(dados.endereco()),
				Texto.vazioComoNulo(dados.observacoes()));
	}

	static ClienteResumo resumo(Cliente c) {
		return new ClienteResumo(c.getId(), c.getNome(), c.getCpf(), c.getTelefone(), c.getEndereco(),
				c.getObservacoes(), c.isAtivo(), c.getCriadoEm(), c.getFamiliaId(), c.getVersao());
	}

}
