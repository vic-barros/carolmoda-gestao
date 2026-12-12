package br.com.carolmoda.caixa.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.carolmoda.caixa.model.ConferenciaCaixa;

public interface ConferenciaCaixaRepository extends JpaRepository<ConferenciaCaixa, Long> {

	List<ConferenciaCaixa> findBySessaoId(Long sessaoId);

}
