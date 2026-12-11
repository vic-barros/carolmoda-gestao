package br.com.carolmoda.caixa.web;

import java.math.BigDecimal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.carolmoda.caixa.CaixaService;
import br.com.carolmoda.caixa.SessaoDeCaixaResumo;
import br.com.carolmoda.caixa.TipoDeMovimento;

@RestController
@RequestMapping("/api/caixa")
class CaixaController {

	private final CaixaService caixa;

	CaixaController(CaixaService caixa) {
		this.caixa = caixa;
	}

	record Abertura(
			@NotNull(message = "Informe o troco inicial (pode ser zero).")
			@PositiveOrZero(message = "O troco inicial não pode ser negativo.")
			@Digits(integer = 10, fraction = 2, message = "Use no máximo 2 casas decimais.") BigDecimal trocoInicial) {
	}

	record Movimento(
			@NotNull(message = "Informe o valor.")
			@Positive(message = "O valor precisa ser maior que zero.")
			@Digits(integer = 10, fraction = 2, message = "Use no máximo 2 casas decimais.") BigDecimal valor,
			@NotBlank(message = "Informe o motivo.") @Size(max = 200, message = "Use no máximo 200 caracteres.") String motivo) {
	}

	/** Caixa aberto no momento, ou 204 sem conteúdo quando o caixa está fechado. */
	@GetMapping("/atual")
	ResponseEntity<SessaoDeCaixaResumo> atual() {
		return caixa.atual().map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
	}

	@PostMapping("/abrir")
	@ResponseStatus(HttpStatus.CREATED)
	SessaoDeCaixaResumo abrir(@Valid @RequestBody Abertura abertura) {
		return caixa.abrir(abertura.trocoInicial());
	}

	@PostMapping("/sangria")
	SessaoDeCaixaResumo sangria(@Valid @RequestBody Movimento movimento) {
		return caixa.registrar(TipoDeMovimento.SANGRIA, movimento.valor(), movimento.motivo());
	}

	@PostMapping("/suprimento")
	SessaoDeCaixaResumo suprimento(@Valid @RequestBody Movimento movimento) {
		return caixa.registrar(TipoDeMovimento.SUPRIMENTO, movimento.valor(), movimento.motivo());
	}

}
