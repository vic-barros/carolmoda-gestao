package br.com.carolmoda.seguranca.repository;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import br.com.carolmoda.seguranca.model.Usuario;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

	Optional<Usuario> findByLogin(String login);

	boolean existsByLogin(String login);

	long countByAtivoTrue();

	boolean existsByIdAndAtivoTrue(Long id);

	/**
	 * As usuárias ativas, travadas até o fim da transação. Duas donas desativando uma à outra ao mesmo tempo não
	 * podem deixar o sistema sem ninguém para entrar: a segunda espera e conta de novo.
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select u from Usuario u where u.ativo = true")
	List<Usuario> travarAtivas();

	List<Usuario> findAllByOrderByNomeAsc();

}
