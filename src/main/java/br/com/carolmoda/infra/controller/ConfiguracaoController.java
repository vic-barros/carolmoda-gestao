package br.com.carolmoda.infra.controller;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.carolmoda.infra.dto.ConfiguracaoDaLoja;
import br.com.carolmoda.infra.dto.NovaConfiguracaoDaLoja;
import br.com.carolmoda.infra.service.ConfiguracaoService;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/configuracoes")
@RequiredArgsConstructor
class ConfiguracaoController {

	private final ConfiguracaoService configuracoes;

	@GetMapping
	ConfiguracaoDaLoja atual() {
		return configuracoes.atual();
	}

	@PutMapping
	ConfiguracaoDaLoja atualizar(@Valid @RequestBody NovaConfiguracaoDaLoja nova) {
		return configuracoes.atualizar(nova);
	}

}
