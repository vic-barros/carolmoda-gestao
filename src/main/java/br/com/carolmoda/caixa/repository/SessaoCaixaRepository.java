package br.com.carolmoda.caixa.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.carolmoda.caixa.model.SessaoCaixa;

public interface SessaoCaixaRepository extends JpaRepository<SessaoCaixa, Long> {

	Optional<SessaoCaixa> findBySituacao(SessaoCaixa.Situacao situacao);

}
