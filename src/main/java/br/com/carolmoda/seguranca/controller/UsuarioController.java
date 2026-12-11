package br.com.carolmoda.seguranca.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.carolmoda.seguranca.dto.NovaUsuaria;
import br.com.carolmoda.seguranca.dto.RedefinicaoDeSenha;
import br.com.carolmoda.seguranca.dto.TrocaDeSenha;
import br.com.carolmoda.seguranca.dto.UsuarioResumo;
import br.com.carolmoda.seguranca.service.UsuarioAtual;
import br.com.carolmoda.seguranca.service.UsuarioService;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/usuarios")
@RequiredArgsConstructor
class UsuarioController {

	private final UsuarioService usuarios;
	private final UsuarioAtual usuarioAtual;

	@GetMapping
	List<UsuarioResumo> listar() {
		return usuarios.listar();
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	UsuarioResumo criar(@Valid @RequestBody NovaUsuaria nova) {
		return usuarios.criar(nova.nome(), nova.login(), nova.senha());
	}

	@PutMapping("/minha-senha")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void alterarMinhaSenha(@Valid @RequestBody TrocaDeSenha troca) {
		usuarios.alterarMinhaSenha(usuarioAtual.obter().id(), troca.senhaAtual(), troca.novaSenha());
	}

	@PutMapping("/{id}/senha")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void redefinirSenha(@PathVariable Long id, @Valid @RequestBody RedefinicaoDeSenha redefinicao) {
		usuarios.redefinirSenha(id, redefinicao.novaSenha());
	}

	@PostMapping("/{id}/desativar")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void desativar(@PathVariable Long id) {
		usuarios.desativar(id, usuarioAtual.obter().id());
	}

	@PostMapping("/{id}/ativar")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void ativar(@PathVariable Long id) {
		usuarios.ativar(id);
	}

}
