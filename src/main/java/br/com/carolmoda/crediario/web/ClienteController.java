package br.com.carolmoda.crediario.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.hibernate.validator.constraints.br.CPF;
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

import br.com.carolmoda.crediario.ClienteResumo;
import br.com.carolmoda.crediario.ClienteService;
import br.com.carolmoda.crediario.NovosDadosDaCliente;
import br.com.carolmoda.shared.Pagina;

@RestController
@RequestMapping("/api/clientes")
class ClienteController {

	private final ClienteService clientes;

	ClienteController(ClienteService clientes) {
		this.clientes = clientes;
	}

	record FormularioDaCliente(
			@NotBlank(message = "Informe o nome.") @Size(max = 120, message = "Use no máximo 120 caracteres.") String nome,
			@CPF(message = "CPF inválido.") String cpf,
			@NotBlank(message = "Informe o telefone.") String telefone,
			@Size(max = 200, message = "Use no máximo 200 caracteres.") String endereco,
			@Size(max = 500, message = "Use no máximo 500 caracteres.") String observacoes) {

		/** CPF em branco quer dizer "sem CPF"; sem isso a validação de CPF recusaria o texto vazio. */
		FormularioDaCliente {
			if (cpf != null && cpf.isBlank()) {
				cpf = null;
			}
		}

		NovosDadosDaCliente paraDados() {
			return new NovosDadosDaCliente(nome, cpf, telefone, endereco, observacoes);
		}
	}

	/**
	 * Busca por nome (sem precisar de acento), CPF ou telefone. Sem termo, lista todas em ordem alfabética.
	 */
	@GetMapping
	Pagina<ClienteResumo> buscar(@RequestParam(defaultValue = "") String busca,
			@RequestParam(defaultValue = "false") boolean incluirInativas,
			@RequestParam(defaultValue = "0") int pagina,
			@RequestParam(defaultValue = "20") int tamanho) {
		return clientes.buscar(busca, incluirInativas, pagina, tamanho);
	}

	@GetMapping("/{id}")
	ClienteResumo obter(@PathVariable Long id) {
		return clientes.obter(id);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	ClienteResumo cadastrar(@Valid @RequestBody FormularioDaCliente formulario) {
		return clientes.cadastrar(formulario.paraDados());
	}

	@PutMapping("/{id}")
	ClienteResumo atualizar(@PathVariable Long id, @Valid @RequestBody FormularioDaCliente formulario) {
		return clientes.atualizar(id, formulario.paraDados());
	}

	@PostMapping("/{id}/inativar")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void inativar(@PathVariable Long id) {
		clientes.inativar(id);
	}

	@PostMapping("/{id}/reativar")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void reativar(@PathVariable Long id) {
		clientes.reativar(id);
	}

}
