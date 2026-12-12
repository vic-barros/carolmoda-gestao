package br.com.carolmoda.caixa.repository;

import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import br.com.carolmoda.caixa.model.SessaoCaixa;

public interface SessaoCaixaRepository extends JpaRepository<SessaoCaixa, Long> {

	Optional<SessaoCaixa> findBySituacao(SessaoCaixa.Situacao situacao);

	/**
	 * Sessão aberta, travada até o fim da transação. Quem lança algo no caixa usa este método, para que
	 * uma venda e o fechamento nunca aconteçam ao mesmo tempo.
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select s from SessaoCaixa s where s.situacao = :situacao")
	Optional<SessaoCaixa> travarPorSituacao(SessaoCaixa.Situacao situacao);

}
