package br.com.carolmoda.infra.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.carolmoda.infra.dto.BackupResumo;
import br.com.carolmoda.infra.dto.MotivoDoBackup;
import br.com.carolmoda.infra.dto.SituacaoDoBackup;
import br.com.carolmoda.infra.service.BackupService;
import br.com.carolmoda.seguranca.service.UsuarioAtual;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/backups")
@RequiredArgsConstructor
class BackupController {

	private final BackupService backup;
	private final UsuarioAtual usuarioAtual;

	/** Quadro "Backup" das Configurações: último backup, pastas e histórico. */
	@GetMapping
	SituacaoDoBackup situacao() {
		return backup.situacao();
	}

	/** Botão "Fazer backup agora". Responde com o resultado, de sucesso ou falha. */
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	BackupResumo fazerAgora() {
		return backup.fazer(MotivoDoBackup.MANUAL, usuarioAtual.obter().id());
	}

}
