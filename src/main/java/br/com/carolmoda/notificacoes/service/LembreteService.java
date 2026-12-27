package br.com.carolmoda.notificacoes.service;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.notificacoes.dto.LembreteRegistrado;
import br.com.carolmoda.notificacoes.model.LembreteEnviado;
import br.com.carolmoda.notificacoes.repository.LembreteEnviadoRepository;
import br.com.carolmoda.seguranca.service.UsuarioAtual;
import lombok.RequiredArgsConstructor;

/** Lembretes mandados pelo WhatsApp (RF43): dono do {@link LembreteEnviadoRepository} para gravar. */
@Service
@Transactional
@RequiredArgsConstructor
public class LembreteService {

	private final LembreteEnviadoRepository lembretes;
	private final UsuarioAtual usuarioAtual;

	private final Clock relogio;

	/** Anota que o lembrete da parcela foi aberto no WhatsApp; a parcela já foi conferida pelo caso de uso. */
	public LembreteRegistrado registrar(Long parcelaId) {
		LembreteEnviado lembrete = lembretes.save(new LembreteEnviado(parcelaId, usuarioAtual.obter().id(), LocalDateTime.now(relogio)));
		return new LembreteRegistrado(parcelaId, lembrete.getEnviadoEm(), lembrete.getEnviadoPor());
	}

}
