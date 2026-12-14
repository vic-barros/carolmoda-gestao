package br.com.carolmoda.crediario.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.carolmoda.crediario.model.EstornoRecebimento;

public interface EstornoRecebimentoRepository extends JpaRepository<EstornoRecebimento, Long> {

	boolean existsByRecebimentoId(Long recebimentoId);

	Optional<EstornoRecebimento> findByRecebimentoId(Long recebimentoId);

	List<EstornoRecebimento> findByRecebimentoIdIn(Collection<Long> recebimentos);

	List<EstornoRecebimento> findBySessaoCaixaId(Long sessaoCaixaId);

	List<EstornoRecebimento> findByEstornadoEmGreaterThanEqualAndEstornadoEmLessThanOrderByEstornadoEmAscIdAsc(
			LocalDateTime inicio, LocalDateTime fim);

}
