package br.com.carolmoda.crediario.service;

import java.math.BigDecimal;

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
import br.com.carolmoda.shared.exception.RecursoNaoEncontradoException;
import br.com.carolmoda.shared.exception.RegraDeNegocioException;
import br.com.carolmoda.shared.util.Dinheiro;
import br.com.carolmoda.shared.util.Texto;
import lombok.RequiredArgsConstructor;

/**
 * Cadastro de clientes (RF45, RN19).
 */
@Service
@Transactional
@RequiredArgsConstructor
public class ClienteService {

	public static final int TAMANHO_MAXIMO_PAGINA = 100;

	private final ClienteRepository clientes;
	private final CrediarioService crediario;
	private final UsuarioAtual usuarioAtual;

	@Transactional(readOnly = true)
	public Pagina<ClienteResumo> buscar(String termo, boolean incluirInativas, int pagina, int tamanho) {
		String termoNormalizado = Texto.paraBusca(termo);
		String digitos = Texto.somenteDigitos(termo);
		PageRequest paginacao = PageRequest.of(Math.max(pagina, 0), Math.clamp(tamanho, 1, TAMANHO_MAXIMO_PAGINA),
				Sort.by("nomeBusca"));
		return Pagina.de(clientes.buscar(termoNormalizado, digitos, incluirInativas, paginacao),
				ClienteService::resumo);
	}

	@Transactional(readOnly = true)
	public ClienteResumo obter(Long id) {
		return resumo(buscarEntidade(id));
	}

	public ClienteResumo cadastrar(NovosDadosDaCliente dados) {
		DadosDaCliente normalizados = normalizar(dados);
		if (normalizados.cpf() != null && clientes.existsByCpf(normalizados.cpf())) {
			throw new RegraDeNegocioException("Já existe uma cliente cadastrada com este CPF.");
		}
		Cliente cliente = clientes.save(new Cliente(normalizados, usuarioAtual.obter().id()));
		return resumo(cliente);
	}

	public ClienteResumo atualizar(Long id, NovosDadosDaCliente dados) {
		Cliente cliente = buscarEntidade(id);
		DadosDaCliente normalizados = normalizar(dados);
		if (normalizados.cpf() != null && clientes.existsByCpfAndIdNot(normalizados.cpf(), id)) {
			throw new RegraDeNegocioException("Já existe outra cliente cadastrada com este CPF.");
		}
		cliente.atualizar(normalizados, usuarioAtual.obter().id());
		return resumo(cliente);
	}

	/**
	 * Inativa a cliente: ela some da busca padrão, mas o histórico fica guardado.
	 * Cliente com saldo devedor no crediário não pode ser inativada (RN19).
	 */
	public void inativar(Long id) {
		Cliente cliente = buscarEntidade(id);
		BigDecimal saldo = crediario.saldoDevedor(id);
		if (saldo.signum() > 0) {
			throw new RegraDeNegocioException("Esta cliente deve %s no crediário e não pode ser inativada."
					.formatted(Dinheiro.formatar(saldo)));
		}
		cliente.inativar(usuarioAtual.obter().id());
	}

	public void reativar(Long id) {
		buscarEntidade(id).reativar(usuarioAtual.obter().id());
	}

	private Cliente buscarEntidade(Long id) {
		return clientes.findById(id)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Cliente não encontrada."));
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
				c.getObservacoes(), c.isAtivo(), c.getCriadoEm(), c.getFamiliaId());
	}

}
