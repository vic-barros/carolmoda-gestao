package br.com.carolmoda.crediario.repository;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import br.com.carolmoda.crediario.model.MovimentoDeCredito;
import br.com.carolmoda.crediario.model.TipoDeCredito;

public interface MovimentoDeCreditoRepository extends JpaRepository<MovimentoDeCredito, Long> {

	@Query("select coalesce(sum(m.valor), 0) from MovimentoDeCredito m where m.clienteId = :clienteId")
	BigDecimal saldo(Long clienteId);

	List<MovimentoDeCredito> findByClienteIdOrderByRegistradoEmDescIdDesc(Long clienteId);

	List<MovimentoDeCredito> findByVendaIdAndTipo(Long vendaId, TipoDeCredito tipo);

	List<MovimentoDeCredito> findByRecebimentoIdAndTipo(Long recebimentoId, TipoDeCredito tipo);

}
