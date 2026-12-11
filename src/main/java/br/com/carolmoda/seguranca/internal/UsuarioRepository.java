package br.com.carolmoda.seguranca.internal;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

	Optional<Usuario> findByLogin(String login);

	boolean existsByLogin(String login);

	long countByAtivoTrue();

	List<Usuario> findAllByOrderByNomeAsc();

}
