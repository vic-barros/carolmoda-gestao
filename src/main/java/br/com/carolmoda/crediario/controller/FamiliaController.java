package br.com.carolmoda.crediario.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.carolmoda.crediario.casodeuso.FichasDeFamilia;
import br.com.carolmoda.crediario.dto.FamiliaResumo;
import br.com.carolmoda.crediario.dto.NomeDaFamilia;
import br.com.carolmoda.crediario.dto.NovaFamilia;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/crediario/familias")
@RequiredArgsConstructor
class FamiliaController {

	private final FichasDeFamilia familias;

	@GetMapping
	List<FamiliaResumo> buscar(@RequestParam(required = false) String busca) {
		return familias.buscar(busca);
	}

	@GetMapping("/{id}")
	FamiliaResumo obter(@PathVariable Long id) {
		return familias.obter(id);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	FamiliaResumo criar(@Valid @RequestBody NovaFamilia nova) {
		return familias.criar(nova.nome(), nova.clientes());
	}

	@PutMapping("/{id}")
	FamiliaResumo renomear(@PathVariable Long id, @Valid @RequestBody NomeDaFamilia nome) {
		return familias.renomear(id, nome.nome());
	}

	@PostMapping("/{id}/membros/{clienteId}")
	FamiliaResumo adicionar(@PathVariable Long id, @PathVariable Long clienteId) {
		return familias.adicionar(id, clienteId);
	}

	@PostMapping("/{id}/membros/{clienteId}/remover")
	FamiliaResumo remover(@PathVariable Long id, @PathVariable Long clienteId) {
		return familias.remover(id, clienteId);
	}

}
