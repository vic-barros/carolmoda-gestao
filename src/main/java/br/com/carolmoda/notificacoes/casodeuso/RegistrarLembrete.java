package br.com.carolmoda.notificacoes.casodeuso;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.crediario.service.CrediarioService;
import br.com.carolmoda.notificacoes.dto.LembreteRegistrado;
import br.com.carolmoda.notificacoes.service.LembreteService;
import lombok.RequiredArgsConstructor;

/** Anota que o lembrete de uma parcela foi mandado pelo WhatsApp (RF43): confere a parcela no crediário e grava. */
@Service
@RequiredArgsConstructor
public class RegistrarLembrete {

	private final CrediarioService crediario;
	private final LembreteService lembretes;

	@Transactional
	public LembreteRegistrado executar(Long parcelaId) {
		crediario.exigirParcela(parcelaId);
		return lembretes.registrar(parcelaId);
	}

}
