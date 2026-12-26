package br.com.carolmoda.crediario.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.com.carolmoda.crediario.model.Cliente;

public interface ClienteRepository extends JpaRepository<Cliente, Long> {

	boolean existsByCpf(String cpf);

	Optional<Cliente> findByCpf(String cpf);

	List<Cliente> findByTelefone(String telefone);

	List<Cliente> findByFamiliaIdInOrderByNomeBusca(Collection<Long> familiaIds);

	long countByAtivoTrue();

	boolean existsByCpfAndIdNot(String cpf, Long id);

	/**
	 * Busca por parte do nome (sem acentos) ou, quando o termo tem dígitos, por parte do CPF ou do telefone.
	 * Termo vazio lista todas.
	 */
	@Query("""
			select c from Cliente c
			where (:incluirInativas = true or c.ativo = true)
			  and (:termo = ''
			       or c.nomeBusca like concat('%', :termo, '%')
			       or (:digitos <> '' and (c.cpf like concat('%', :digitos, '%')
			                              or c.telefone like concat('%', :digitos, '%'))))
			""")
	Page<Cliente> buscar(@Param("termo") String termo, @Param("digitos") String digitos,
			@Param("incluirInativas") boolean incluirInativas, Pageable pagina);

}
