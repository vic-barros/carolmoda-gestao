package br.com.carolmoda.seguranca.web;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.carolmoda.seguranca.UsuarioAtual;
import br.com.carolmoda.seguranca.UsuarioResumo;
import br.com.carolmoda.seguranca.UsuarioService;

@RestController
@RequestMapping("/api/usuarios")
class UsuarioController {

	private final UsuarioService usuarios;
	private final UsuarioAtual usuarioAtual;

	UsuarioController(UsuarioService usuarios, UsuarioAtual usuarioAtual) {
		this.usuarios = usuarios;
		this.usuarioAtual = usuarioAtual;
	}

	record NovaUsuaria(
			@NotBlank(message = "Informe o nome.") @Size(max = 100, message = "Use no máximo 100 caracteres.") String nome,
			@NotBlank(message = "Informe o login.") @Size(max = 50, message = "Use no máximo 50 caracteres.") String login,
			@NotBlank(message = "Informe a senha.") String senha) {
	}

	record TrocaDeSenha(@NotBlank(message = "Informe a senha atual.") String senhaAtual,
			@NotBlank(message = "Informe a nova senha.") String novaSenha) {
	}

	record RedefinicaoDeSenha(@NotBlank(message = "Informe a nova senha.") String novaSenha) {
	}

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
