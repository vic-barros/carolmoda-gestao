package br.com.carolmoda.infra.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.carolmoda.infra.model.BackupRealizado;

public interface BackupRealizadoRepository extends JpaRepository<BackupRealizado, Long> {

	Optional<BackupRealizado> findFirstBySituacaoOrderByConcluidoEmDescIdDesc(String situacao);

	List<BackupRealizado> findTop10ByOrderByConcluidoEmDescIdDesc();

}
