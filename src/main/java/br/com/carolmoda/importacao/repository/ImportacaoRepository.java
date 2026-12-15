package br.com.carolmoda.importacao.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.carolmoda.importacao.model.Importacao;

public interface ImportacaoRepository extends JpaRepository<Importacao, Long> {

	Optional<Importacao> findByHashArquivo(String hashArquivo);

	List<Importacao> findAllByOrderByImportadaEmDesc();

}
