package br.com.carolmoda.caixa.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.carolmoda.caixa.model.MovimentoCaixa;

public interface MovimentoCaixaRepository extends JpaRepository<MovimentoCaixa, Long> {

	List<MovimentoCaixa> findBySessaoIdOrderByRegistradoEmAscIdAsc(Long sessaoId);

}
