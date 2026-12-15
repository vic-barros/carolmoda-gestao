package br.com.carolmoda.vendas.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.carolmoda.vendas.dto.DestinoDaDevolucao;
import br.com.carolmoda.vendas.model.Devolucao;

public interface DevolucaoRepository extends JpaRepository<Devolucao, Long> {

	List<Devolucao> findByVendaIdOrderByRegistradaEmAscIdAsc(Long vendaId);

	List<Devolucao> findByVendaIdIn(Collection<Long> vendas);

	List<Devolucao> findBySessaoCaixaIdAndDestino(Long sessaoCaixaId, DestinoDaDevolucao destino);

	List<Devolucao> findByRegistradaEmGreaterThanEqualAndRegistradaEmLessThanOrderByRegistradaEmAscIdAsc(
			LocalDateTime inicio, LocalDateTime fim);

}
