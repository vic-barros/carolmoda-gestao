package br.com.carolmoda.caixa.internal;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MovimentoCaixaRepository extends JpaRepository<MovimentoCaixa, Long> {

	List<MovimentoCaixa> findBySessaoIdOrderByRegistradoEmAscIdAsc(Long sessaoId);

}
