package br.com.carolmoda.crediario.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import br.com.carolmoda.crediario.model.Familia;

public interface FamiliaRepository extends JpaRepository<Familia, Long> {

	/** Famílias cujo nome contém o termo (sem acentos); termo vazio lista todas. */
	@Query("select f from Familia f where :termo = '' or f.nomeBusca like concat('%', :termo, '%') order by f.nomeBusca")
	List<Familia> buscar(String termo);

	List<Familia> findByNomeBuscaOrderByIdAsc(String nomeBusca);

}
