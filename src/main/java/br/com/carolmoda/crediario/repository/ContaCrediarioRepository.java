package br.com.carolmoda.crediario.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import br.com.carolmoda.crediario.model.ContaCrediario;

public interface ContaCrediarioRepository extends JpaRepository<ContaCrediario, Long> {

	@EntityGraph(attributePaths = "parcelas")
	List<ContaCrediario> findByClienteIdOrderByDataDaCompraAscCriadaEmAscIdAsc(Long clienteId);

	@EntityGraph(attributePaths = "parcelas")
	Optional<ContaCrediario> findByVendaId(Long vendaId);

	@EntityGraph(attributePaths = "parcelas")
	List<ContaCrediario> findByVendaIdIn(Collection<Long> vendaIds);

	@EntityGraph(attributePaths = "parcelas")
	List<ContaCrediario> findByClienteIdIn(Collection<Long> clienteIds);

	/** Compras do papel já importadas para a cliente, para não importar a mesma duas vezes. */
	List<ContaCrediario> findByClienteIdAndOrigem(Long clienteId, ContaCrediario.Origem origem);

}
