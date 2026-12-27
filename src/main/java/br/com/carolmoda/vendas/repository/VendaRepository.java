package br.com.carolmoda.vendas.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import br.com.carolmoda.vendas.model.SituacaoDaVenda;
import br.com.carolmoda.vendas.model.Venda;

public interface VendaRepository extends JpaRepository<Venda, Long> {

	/** A venda, travada até o fim da transação (cancelamento e devolução não podem se cruzar). */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select v from Venda v where v.id = :id")
	Optional<Venda> travar(Long id);

	List<Venda> findBySessaoCaixaIdAndSituacao(Long sessaoCaixaId, SituacaoDaVenda situacao);

	/** Vendas de um período, da mais recente para a mais antiga. {@code fim} fica de fora. */
	List<Venda> findByRegistradaEmGreaterThanEqualAndRegistradaEmLessThanOrderByRegistradaEmDescIdDesc(
			LocalDateTime inicio, LocalDateTime fim);

	// ----- Totais para o dashboard e os relatórios. Período: [inicio, fim). -----

	@Query(value = """
			select cast(v.registrada_em as date) as data, count(*) as quantidade, sum(v.valor_total) as total
			from venda v
			where v.situacao = 'CONCLUIDA' and v.registrada_em >= :inicio and v.registrada_em < :fim
			group by cast(v.registrada_em as date) order by 1""", nativeQuery = true)
	List<PorDia> totaisPorDia(LocalDateTime inicio, LocalDateTime fim);

	@Query(value = """
			select p.forma as forma, count(*) as quantidade, sum(p.valor) as valor
			from venda v join pagamento_venda p on p.venda_id = v.id
			where v.situacao = 'CONCLUIDA' and v.registrada_em >= :inicio and v.registrada_em < :fim
			group by p.forma""", nativeQuery = true)
	List<PorForma> totaisPorForma(LocalDateTime inicio, LocalDateTime fim);

	@Query(value = """
			select v.registrada_por as usuaria, count(*) as quantidade, sum(v.valor_total) as total
			from venda v
			where v.situacao = 'CONCLUIDA' and v.registrada_em >= :inicio and v.registrada_em < :fim
			group by v.registrada_por""", nativeQuery = true)
	List<PorUsuaria> totaisPorUsuaria(LocalDateTime inicio, LocalDateTime fim);

	@Query(value = """
			select v.situacao as situacao, count(*) as quantidade, sum(v.valor_total) as total
			from venda v where v.registrada_em >= :inicio and v.registrada_em < :fim
			group by v.situacao""", nativeQuery = true)
	List<PorSituacao> totaisPorSituacao(LocalDateTime inicio, LocalDateTime fim);

	interface PorDia {
		LocalDate getData();
		long getQuantidade();
		BigDecimal getTotal();
	}

	interface PorForma {
		String getForma();
		long getQuantidade();
		BigDecimal getValor();
	}

	interface PorUsuaria {
		Long getUsuaria();
		long getQuantidade();
		BigDecimal getTotal();
	}

	interface PorSituacao {
		String getSituacao();
		long getQuantidade();
		BigDecimal getTotal();
	}

}
