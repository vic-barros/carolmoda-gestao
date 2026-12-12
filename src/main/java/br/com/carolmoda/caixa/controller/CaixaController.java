package br.com.carolmoda.caixa.controller;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.carolmoda.caixa.dto.AberturaDeCaixa;
import br.com.carolmoda.caixa.dto.FechamentoDeCaixa;
import br.com.carolmoda.caixa.dto.NovoMovimentoDeCaixa;
import br.com.carolmoda.caixa.dto.SessaoDeCaixaResumo;
import br.com.carolmoda.caixa.model.TipoDeMovimento;
import br.com.carolmoda.caixa.service.CaixaService;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/caixa")
@RequiredArgsConstructor
class CaixaController {

	private final CaixaService caixa;

	/** Caixa aberto no momento, ou 204 sem conteúdo quando o caixa está fechado. */
	@GetMapping("/atual")
	ResponseEntity<SessaoDeCaixaResumo> atual() {
		return caixa.atual().map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
	}

	@PostMapping("/abrir")
	@ResponseStatus(HttpStatus.CREATED)
	SessaoDeCaixaResumo abrir(@Valid @RequestBody AberturaDeCaixa abertura) {
		return caixa.abrir(abertura.trocoInicial());
	}

	@PostMapping("/sangria")
	SessaoDeCaixaResumo sangria(@Valid @RequestBody NovoMovimentoDeCaixa movimento) {
		return caixa.registrar(TipoDeMovimento.SANGRIA, movimento.valor(), movimento.motivo());
	}

	@PostMapping("/suprimento")
	SessaoDeCaixaResumo suprimento(@Valid @RequestBody NovoMovimentoDeCaixa movimento) {
		return caixa.registrar(TipoDeMovimento.SUPRIMENTO, movimento.valor(), movimento.motivo());
	}

	/** Fecha o caixa aberto com os valores conferidos em cada destino (RF29). */
	@PostMapping("/fechar")
	SessaoDeCaixaResumo fechar(@Valid @RequestBody FechamentoDeCaixa conferido) {
		return caixa.fechar(conferido);
	}

	/** Qualquer sessão, aberta ou fechada (para consultar fechamentos anteriores). */
	@GetMapping("/sessoes/{id}")
	SessaoDeCaixaResumo sessao(@PathVariable Long id) {
		return caixa.obter(id);
	}

}
