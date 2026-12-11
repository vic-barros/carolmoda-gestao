package br.com.carolmoda.seguranca.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.carolmoda.seguranca.model.Usuario;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

	Optional<Usuario> findByLogin(String login);

	boolean existsByLogin(String login);

	long countByAtivoTrue();

	List<Usuario> findAllByOrderByNomeAsc();

}
