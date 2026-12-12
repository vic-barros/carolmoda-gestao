package br.com.carolmoda.crediario.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import br.com.carolmoda.crediario.model.ContaCrediario;

public interface ContaCrediarioRepository extends JpaRepository<ContaCrediario, Long> {

	@EntityGraph(attributePaths = "parcelas")
	List<ContaCrediario> findByClienteIdOrderByCriadaEmAscIdAsc(Long clienteId);

	@EntityGraph(attributePaths = "parcelas")
	Optional<ContaCrediario> findByVendaId(Long vendaId);

}
