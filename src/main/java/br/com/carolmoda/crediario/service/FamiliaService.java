package br.com.carolmoda.crediario.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.crediario.model.Familia;
import br.com.carolmoda.crediario.repository.FamiliaRepository;
import br.com.carolmoda.seguranca.service.UsuarioAtual;
import br.com.carolmoda.shared.exception.RecursoNaoEncontradoException;
import br.com.carolmoda.shared.util.Texto;
import lombok.RequiredArgsConstructor;

/**
 * Fichas de família (RF46): só a ficha em si (nome). Quem são os membros fica no cadastro de cada cliente
 * ({@link ClienteService}); juntar as duas coisas com o saldo de cada uma é o caso de uso {@code FichasDeFamilia}.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class FamiliaService {

	private final FamiliaRepository familias;
	private final UsuarioAtual usuarioAtual;

	private final Clock relogio;

	@Transactional(readOnly = true)
	public List<Familia> buscar(String termo) {
		return familias.buscar(Texto.paraBusca(termo));
	}

	@Transactional(readOnly = true)
	public Familia buscarEntidade(Long id) {
		return familias.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Família não encontrada."));
	}

	/** A primeira família com este nome (sem acento, sem diferença de maiúsculas), se existir. */
	@Transactional(readOnly = true)
	public Optional<Familia> porNome(String nome) {
		return familias.findByNomeBuscaOrderByIdAsc(Texto.paraBusca(nome)).stream().findFirst();
	}

	@Transactional(readOnly = true)
	public Optional<Familia> porId(Long id) {
		return familias.findById(id);
	}

	/** Nome de cada família pelo id (uma consulta para a lista toda). */
	@Transactional(readOnly = true)
	public Map<Long, String> nomes(Collection<Long> ids) {
		return familias.findAllById(ids.stream().distinct().toList()).stream()
				.collect(Collectors.toMap(Familia::getId, Familia::getNome));
	}

	public Familia criar(String nome) {
		return familias.save(new Familia(nome, usuarioAtual.obter().id(), LocalDateTime.now(relogio)));
	}

	public Familia renomear(Long id, String nome) {
		Familia familia = buscarEntidade(id);
		familia.renomear(nome);
		return familia;
	}

}
