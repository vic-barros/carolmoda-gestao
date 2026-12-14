package br.com.carolmoda.caixa.repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import br.com.carolmoda.caixa.model.MovimentoCaixa;

public interface MovimentoCaixaRepository extends JpaRepository<MovimentoCaixa, Long> {

	List<MovimentoCaixa> findBySessaoIdOrderByRegistradoEmAscIdAsc(Long sessaoId);

	List<MovimentoCaixa> findByRegistradoEmGreaterThanEqualAndRegistradoEmLessThanOrderByRegistradoEmAscIdAsc(
			LocalDateTime inicio, LocalDateTime fim);

	@Query(value = """
			select m.tipo as tipo, count(*) as quantidade, sum(m.valor) as valor
			from movimento_caixa m where m.registrado_em >= :inicio and m.registrado_em < :fim
			group by m.tipo""", nativeQuery = true)
	List<PorTipo> totaisPorTipo(LocalDateTime inicio, LocalDateTime fim);

	interface PorTipo {
		String getTipo();
		long getQuantidade();
		BigDecimal getValor();
	}

}
