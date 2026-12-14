package br.com.carolmoda.crediario.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import br.com.carolmoda.crediario.model.RecebimentoCrediario;

public interface RecebimentoCrediarioRepository extends JpaRepository<RecebimentoCrediario, Long> {

	List<RecebimentoCrediario> findByClienteIdOrderByRecebidoEmAscIdAsc(Long clienteId);

	List<RecebimentoCrediario> findBySessaoCaixaId(Long sessaoCaixaId);

	List<RecebimentoCrediario> findByRecebidoEmGreaterThanEqualAndRecebidoEmLessThanOrderByRecebidoEmAscIdAsc(
			LocalDateTime inicio, LocalDateTime fim);

	/** Quanto já foi pago de cada parcela, somando os abatimentos dos recebimentos que não foram estornados. */
	@Query("""
			select a.parcelaId as parcelaId, sum(a.valor) as pago
			from RecebimentoCrediario r join r.abatimentos a
			where a.parcelaId in :parcelas
			  and not exists (select 1 from EstornoRecebimento e where e.recebimentoId = r.id)
			group by a.parcelaId""")
	List<PagoPorParcela> pagoPorParcela(Collection<Long> parcelas);

	interface PagoPorParcela {

		Long getParcelaId();

		BigDecimal getPago();

	}

	// ----- Totais para o dashboard e os relatórios. Período: [inicio, fim). -----

	/** Recebimentos que não foram estornados, por dia. */
	@Query(value = """
			select cast(r.recebido_em as date) as data, count(*) as quantidade, sum(r.valor) as valor
			from recebimento_crediario r
			where r.recebido_em >= :inicio and r.recebido_em < :fim
			  and not exists (select 1 from estorno_recebimento e where e.recebimento_id = r.id)
			group by cast(r.recebido_em as date) order by 1""", nativeQuery = true)
	List<PorDia> recebidoPorDia(LocalDateTime inicio, LocalDateTime fim);

	/** Recebimentos que não foram estornados, por forma. */
	@Query(value = """
			select r.forma as forma, count(*) as quantidade, sum(r.valor) as valor
			from recebimento_crediario r
			where r.recebido_em >= :inicio and r.recebido_em < :fim
			  and not exists (select 1 from estorno_recebimento e where e.recebimento_id = r.id)
			group by r.forma""", nativeQuery = true)
	List<PorForma> recebidoPorForma(LocalDateTime inicio, LocalDateTime fim);

	/** Todos os recebimentos do período, estornados ou não (o dinheiro entrou naquele dia). */
	@Query(value = """
			select r.forma as forma, count(*) as quantidade, sum(r.valor) as valor
			from recebimento_crediario r
			where r.recebido_em >= :inicio and r.recebido_em < :fim
			group by r.forma""", nativeQuery = true)
	List<PorForma> entradasPorForma(LocalDateTime inicio, LocalDateTime fim);

	/** Estornos feitos no período, pela data do estorno (o dinheiro saiu naquele dia). */
	@Query(value = """
			select r.forma as forma, count(*) as quantidade, sum(r.valor) as valor
			from estorno_recebimento e join recebimento_crediario r on r.id = e.recebimento_id
			where e.estornado_em >= :inicio and e.estornado_em < :fim
			group by r.forma""", nativeQuery = true)
	List<PorForma> estornosPorForma(LocalDateTime inicio, LocalDateTime fim);

	interface PorDia {
		LocalDate getData();
		long getQuantidade();
		BigDecimal getValor();
	}

	interface PorForma {
		String getForma();
		long getQuantidade();
		BigDecimal getValor();
	}

}
