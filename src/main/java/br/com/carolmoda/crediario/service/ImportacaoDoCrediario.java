package br.com.carolmoda.crediario.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.crediario.dto.CompraDoPapel;
import br.com.carolmoda.crediario.dto.ConferenciaDaFicha;
import br.com.carolmoda.crediario.dto.ConferenciaDaFicha.ErroDeLinha;
import br.com.carolmoda.crediario.dto.FichaDoPapel;
import br.com.carolmoda.crediario.dto.GravacaoDoPapel;
import br.com.carolmoda.crediario.model.Cliente;
import br.com.carolmoda.crediario.model.Cliente.DadosDaCliente;
import br.com.carolmoda.crediario.model.ContaCrediario;
import br.com.carolmoda.crediario.model.Familia;
import br.com.carolmoda.crediario.repository.ClienteRepository;
import br.com.carolmoda.crediario.repository.ContaCrediarioRepository;
import br.com.carolmoda.crediario.repository.FamiliaRepository;
import br.com.carolmoda.seguranca.service.UsuarioAtual;
import br.com.carolmoda.shared.exception.RegraDeNegocioException;
import br.com.carolmoda.shared.util.Datas;
import br.com.carolmoda.shared.util.Dinheiro;
import br.com.carolmoda.shared.util.Texto;
import lombok.RequiredArgsConstructor;

/**
 * Fichas do crediário em papel (RF37): confere contra o que já está cadastrado e grava.
 * <p>
 * Ler o arquivo é trabalho do módulo de importação; aqui só entram fichas já lidas, com os dados no formato certo.
 * A conferência e a gravação usam o mesmo {@link #resolver} para que o que a usuária viu na conferência seja
 * exatamente o que é gravado.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class ImportacaoDoCrediario {

	static final String OBSERVACAO_DA_CLIENTE_NOVA = "Cadastrada pela importação das fichas em papel.";

	private final ClienteRepository clientes;
	private final FamiliaRepository familias;
	private final ContaCrediarioRepository contas;
	private final UsuarioAtual usuarioAtual;

	/** Confere cada ficha contra o banco, sem gravar nada. A lista volta na mesma ordem das fichas. */
	@Transactional(readOnly = true)
	public List<ConferenciaDaFicha> conferir(List<FichaDoPapel> fichas) {
		return resolver(fichas).stream().map(Resolucao::conferencia).toList();
	}

	/**
	 * Grava tudo: clientes novas, famílias novas e uma conta por compra. Se qualquer ficha tiver erro, não grava
	 * nada; como roda numa transação só, um erro no meio também desfaz o que já tinha sido gravado.
	 */
	public GravacaoDoPapel gravar(Long importacaoId, List<FichaDoPapel> fichas) {
		List<Resolucao> resolvidas = resolver(fichas);
		long comErro = resolvidas.stream().filter(r -> !r.conferencia().erros().isEmpty()).count();
		if (comErro > 0) {
			throw new RegraDeNegocioException("A planilha tem problemas em %d %s. Confira de novo antes de importar."
					.formatted(comErro, comErro == 1 ? "cliente" : "clientes"));
		}
		Long idUsuaria = usuarioAtual.obter().id();
		Map<String, Familia> familiasCriadas = new HashMap<>();
		int novas = 0;
		int compras = 0;
		for (Resolucao r : resolvidas) {
			FichaDoPapel f = r.ficha();
			Cliente cliente;
			if (r.existente() != null) {
				cliente = r.existente();
				if (!cliente.isAtivo()) {
					cliente.reativar(idUsuaria);
				}
			} else {
				cliente = clientes.save(new Cliente(new DadosDaCliente(f.nome(), f.cpf(), f.telefone(), f.endereco(),
						OBSERVACAO_DA_CLIENTE_NOVA), idUsuaria));
				novas++;
			}
			if (f.familia() != null && cliente.getFamiliaId() == null) {
				Familia familia = r.familia() != null ? r.familia()
						: familiasCriadas.computeIfAbsent(Texto.paraBusca(f.familia()),
								chave -> familias.save(new Familia(f.familia(), idUsuaria)));
				cliente.entrarNaFamilia(familia.getId(), idUsuaria);
			}
			for (CompraDoPapel c : f.compras()) {
				contas.save(ContaCrediario.doPapel(cliente.getId(), importacaoId, c.dataDaCompra(), c.descricao(),
						Dinheiro.normalizar(c.valorEmAberto()), c.vencimento(), idUsuaria));
				compras++;
			}
		}
		return new GravacaoDoPapel(novas, resolvidas.size() - novas, familiasCriadas.size(), compras);
	}

	/** O que foi decidido para uma ficha: a cliente que recebe as compras (ou nova) e a família. */
	private record Resolucao(FichaDoPapel ficha, Cliente existente, Familia familia, ConferenciaDaFicha conferencia) {
	}

	private List<Resolucao> resolver(List<FichaDoPapel> fichas) {
		List<Resolucao> resultado = new ArrayList<>();
		// Duas fichas da planilha não podem cair na mesma cliente cadastrada: guarda quem já foi usada.
		Map<Long, Integer> clienteJaUsada = new HashMap<>();
		Set<String> familiasNovasJaAvisadas = new HashSet<>();
		for (FichaDoPapel f : fichas) {
			List<String> avisos = new ArrayList<>();
			List<ErroDeLinha> erros = new ArrayList<>();

			Cliente existente = acharCliente(f, avisos);
			if (existente != null) {
				Integer outraLinha = clienteJaUsada.putIfAbsent(existente.getId(), f.primeiraLinha());
				if (outraLinha != null) {
					erros.add(new ErroDeLinha(f.primeiraLinha(), "Nome",
							"Esta cliente é a mesma da linha %d (%s, já cadastrada). Junte as duas com o mesmo nome e telefone."
									.formatted(outraLinha, existente.getNome())));
				}
				if (!existente.isAtivo()) {
					avisos.add("Está inativa no sistema e vai ser reativada.");
				}
				erros.addAll(comprasJaImportadas(existente, f));
			}

			Familia familia = null;
			boolean familiaNova = false;
			if (f.familia() != null) {
				Optional<Familia> achada = familias.findByNomeBuscaOrderByIdAsc(Texto.paraBusca(f.familia())).stream()
						.findFirst();
				if (existente != null && existente.getFamiliaId() != null) {
					Familia atual = familias.findById(existente.getFamiliaId()).orElse(null);
					if (atual != null && !Texto.paraBusca(atual.getNome()).equals(Texto.paraBusca(f.familia()))) {
						avisos.add("Já é da família \"%s\" e continua nela; a família da planilha fica de fora."
								.formatted(atual.getNome()));
					}
				} else if (achada.isPresent()) {
					familia = achada.get();
				} else {
					familiaNova = true;
					if (familiasNovasJaAvisadas.add(Texto.paraBusca(f.familia()))) {
						avisos.add("A família \"%s\" ainda não existe e vai ser criada.".formatted(f.familia().strip()));
					}
				}
			}
			ConferenciaDaFicha conferencia = new ConferenciaDaFicha(existente == null ? null : existente.getId(),
					existente == null ? null : existente.getNome(), familiaNova, avisos, erros);
			resultado.add(new Resolucao(f, existente, familia, conferencia));
		}
		return resultado;
	}

	/**
	 * Quem já está cadastrada: pelo CPF, quando a planilha tem; senão, pelo telefone com o mesmo nome. O mesmo
	 * telefone com outro nome é outra pessoa (na família, muitas usam o telefone da mãe): vira cliente nova, com aviso.
	 */
	private Cliente acharCliente(FichaDoPapel f, List<String> avisos) {
		if (f.cpf() != null) {
			Optional<Cliente> peloCpf = clientes.findByCpf(f.cpf());
			if (peloCpf.isPresent()) {
				Cliente c = peloCpf.get();
				if (!Texto.paraBusca(c.getNome()).equals(Texto.paraBusca(f.nome()))) {
					avisos.add("O CPF já está cadastrado com o nome \"%s\"; as compras vão para ela.".formatted(c.getNome()));
				}
				return c;
			}
		}
		List<Cliente> peloTelefone = clientes.findByTelefone(f.telefone());
		for (Cliente c : peloTelefone) {
			if (Texto.paraBusca(c.getNome()).equals(Texto.paraBusca(f.nome()))) {
				if (f.cpf() != null && c.getCpf() != null && !c.getCpf().equals(f.cpf())) {
					continue;
				}
				return c;
			}
		}
		if (!peloTelefone.isEmpty()) {
			avisos.add("O telefone é o mesmo de %s, já cadastrada. Vai entrar como outra cliente."
					.formatted(peloTelefone.getFirst().getNome()));
		}
		return null;
	}

	/** A mesma compra (dia e valor) já importada antes para esta cliente: não entra de novo. */
	private List<ErroDeLinha> comprasJaImportadas(Cliente cliente, FichaDoPapel f) {
		List<ContaCrediario> doPapel = contas.findByClienteIdAndOrigem(cliente.getId(), ContaCrediario.Origem.PAPEL);
		List<ErroDeLinha> erros = new ArrayList<>();
		for (CompraDoPapel c : f.compras()) {
			boolean repetida = doPapel.stream().anyMatch(k -> k.getDataDaCompra().equals(c.dataDaCompra())
					&& k.getValorTotal().compareTo(c.valorEmAberto()) == 0);
			if (repetida) {
				erros.add(new ErroDeLinha(c.linha(), "Data da compra",
						"A compra de %s de %s já foi importada para %s.".formatted(Datas.formatar(c.dataDaCompra()),
								Dinheiro.formatar(c.valorEmAberto()), cliente.getNome())));
			}
		}
		return erros;
	}

}
