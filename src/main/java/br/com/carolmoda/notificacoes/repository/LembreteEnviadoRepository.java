package br.com.carolmoda.notificacoes.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import br.com.carolmoda.notificacoes.model.LembreteEnviado;

public interface LembreteEnviadoRepository extends JpaRepository<LembreteEnviado, Long> {

	/** Último lembrete de cada parcela. */
	@Query("""
			select l.parcelaId as parcelaId, max(l.enviadoEm) as enviadoEm
			from LembreteEnviado l where l.parcelaId in :parcelas group by l.parcelaId""")
	List<UltimoLembrete> ultimos(Collection<Long> parcelas);

	interface UltimoLembrete {

		Long getParcelaId();

		LocalDateTime getEnviadoEm();

	}

}
