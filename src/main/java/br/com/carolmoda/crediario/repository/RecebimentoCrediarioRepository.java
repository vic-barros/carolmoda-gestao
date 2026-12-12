package br.com.carolmoda.crediario.repository;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import br.com.carolmoda.crediario.model.RecebimentoCrediario;

public interface RecebimentoCrediarioRepository extends JpaRepository<RecebimentoCrediario, Long> {

	List<RecebimentoCrediario> findByClienteIdOrderByRecebidoEmAscIdAsc(Long clienteId);

	List<RecebimentoCrediario> findBySessaoCaixaId(Long sessaoCaixaId);

	/** Quanto já foi pago de cada parcela, somando os abatimentos de todos os recebimentos. */
	@Query("""
			select a.parcelaId as parcelaId, sum(a.valor) as pago
			from RecebimentoCrediario r join r.abatimentos a
			where a.parcelaId in :parcelas
			group by a.parcelaId""")
	List<PagoPorParcela> pagoPorParcela(Collection<Long> parcelas);

	interface PagoPorParcela {

		Long getParcelaId();

		BigDecimal getPago();

	}

}
