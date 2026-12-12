package br.com.carolmoda.vendas.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.carolmoda.vendas.model.SituacaoDaVenda;
import br.com.carolmoda.vendas.model.Venda;

public interface VendaRepository extends JpaRepository<Venda, Long> {

	List<Venda> findBySessaoCaixaIdAndSituacao(Long sessaoCaixaId, SituacaoDaVenda situacao);

	/** Vendas de um período, da mais recente para a mais antiga. {@code fim} fica de fora. */
	List<Venda> findByRegistradaEmGreaterThanEqualAndRegistradaEmLessThanOrderByRegistradaEmDescIdDesc(
			LocalDateTime inicio, LocalDateTime fim);

}
