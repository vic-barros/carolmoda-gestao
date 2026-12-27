package br.com.carolmoda;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import br.com.carolmoda.shared.util.Datas;

/**
 * Relógio dos testes. Anda junto com o real até um teste mandar ir para outra data; a partir dali continua andando
 * (dois lançamentos seguidos têm horas diferentes, como na loja). Depois de cada teste volta ao normal
 * ({@link TesteDeApi} e {@link TesteSemTransacao} chamam {@link #voltarAoNormal()}).
 * <p>
 * É um {@code @Component @Primary} nas fontes de teste: a varredura do Spring o encontra e ele toma o lugar do
 * relógio da {@code ConfiguracaoDoRelogio} em todos os services.
 */
@Primary
@Component
public class RelogioDeTeste extends Clock {

	private final AtomicReference<Duration> adiantamento = new AtomicReference<>(Duration.ZERO);

	@Override
	public ZoneId getZone() {
		return Datas.FUSO_DA_LOJA;
	}

	@Override
	public Clock withZone(ZoneId zona) {
		return Clock.offset(Clock.system(zona), adiantamento.get());
	}

	@Override
	public Instant instant() {
		return Instant.now().plus(adiantamento.get());
	}

	/** Vai para a data e hora informadas (no fuso da loja) e continua andando a partir dali. */
	public void irPara(LocalDateTime quando) {
		adiantamento.set(Duration.between(Instant.now(), quando.atZone(getZone()).toInstant()));
	}

	public void avancarDias(long dias) {
		adiantamento.updateAndGet(a -> a.plusDays(dias));
	}

	public LocalDate hoje() {
		return LocalDate.now(this);
	}

	public void voltarAoNormal() {
		adiantamento.set(Duration.ZERO);
	}

}
