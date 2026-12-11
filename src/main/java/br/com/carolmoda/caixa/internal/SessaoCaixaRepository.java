package br.com.carolmoda.caixa.internal;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SessaoCaixaRepository extends JpaRepository<SessaoCaixa, Long> {

	Optional<SessaoCaixa> findBySituacao(SessaoCaixa.Situacao situacao);

}
