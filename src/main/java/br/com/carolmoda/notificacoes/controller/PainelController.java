package br.com.carolmoda.notificacoes.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.carolmoda.notificacoes.casodeuso.RegistrarLembrete;
import br.com.carolmoda.notificacoes.dto.ContadorDeAvisos;
import br.com.carolmoda.notificacoes.dto.LembreteRegistrado;
import br.com.carolmoda.notificacoes.dto.PainelDeVencimentos;
import br.com.carolmoda.notificacoes.service.ConsultaDoPainel;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/notificacoes")
@RequiredArgsConstructor
class PainelController {

	private final ConsultaDoPainel painel;
	private final RegistrarLembrete registrarLembrete;

	/** Painel de vencimentos: vencidas, vencem hoje e a vencer, com o lembrete pronto (RF39, RF42). */
	@GetMapping("/painel")
	PainelDeVencimentos painel() {
		return painel.painel();
	}

	/** Números do contador do topo das telas (RF40). */
	@GetMapping("/contador")
	ContadorDeAvisos contador() {
		return painel.contador();
	}

	/** Registra que o lembrete da parcela foi enviado pelo WhatsApp (RF43). */
	@PostMapping("/lembretes/parcelas/{parcelaId}")
	@ResponseStatus(HttpStatus.CREATED)
	LembreteRegistrado lembreteEnviado(@PathVariable Long parcelaId) {
		return registrarLembrete.executar(parcelaId);
	}

}
