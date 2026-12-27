package br.com.carolmoda.infra.service;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import br.com.carolmoda.caixa.dto.CaixaFechado;
import br.com.carolmoda.infra.config.PropriedadesDeBackup;
import br.com.carolmoda.infra.dto.MotivoDoBackup;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Quando o backup roda sozinho: depois do fechamento do caixa e ao iniciar o sistema. Os dois em segundo plano,
 * para não atrasar a tela.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class GatilhosDeBackup {

	private final BackupService backup;
	private final PropriedadesDeBackup propriedades;

	/** Só depois que o fechamento foi gravado de vez (se ele falhar, não há backup). */
	@Async
	@TransactionalEventListener
	public void caixaFechado(CaixaFechado evento) {
		if (propriedades.aoFecharOCaixa()) {
			fazerSemErro(MotivoDoBackup.FECHAMENTO_DO_CAIXA);
		}
	}

	@Async
	@EventListener(ApplicationReadyEvent.class)
	public void sistemaIniciado() {
		if (propriedades.aoIniciar() && backup.precisaDeBackup()) {
			fazerSemErro(MotivoDoBackup.INICIALIZACAO);
		}
	}

	private void fazerSemErro(MotivoDoBackup motivo) {
		try {
			backup.fazer(motivo, null);
		}
		catch (RuntimeException e) {
			log.warn("Backup automático ({}) não rodou: {}", motivo, e.getMessage());
		}
	}

}
