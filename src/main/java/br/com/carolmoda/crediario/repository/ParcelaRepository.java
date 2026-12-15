package br.com.carolmoda.crediario.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import br.com.carolmoda.crediario.model.ContaCrediario;
import br.com.carolmoda.crediario.model.Parcela;

public interface ParcelaRepository extends JpaRepository<Parcela, Long> {

	/** Parcelas de contas abertas com vencimento no período (pagas ou não), da mais antiga para a mais nova. */
	@Query("""
			select p from Parcela p join fetch p.conta c
			where c.situacao = :situacao and p.vencimento between :de and :ate
			  and (:clienteId is null or c.clienteId = :clienteId)
			order by p.vencimento, c.dataDaCompra, c.criadaEm, c.id, p.numero""")
	List<Parcela> doPeriodo(LocalDate de, LocalDate ate, Long clienteId, ContaCrediario.Situacao situacao);

}
