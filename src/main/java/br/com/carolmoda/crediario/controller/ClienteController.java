package br.com.carolmoda.crediario.controller;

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

import br.com.carolmoda.crediario.casodeuso.InativarCliente;
import br.com.carolmoda.crediario.dto.ClienteResumo;
import br.com.carolmoda.crediario.dto.FormularioDaCliente;
import br.com.carolmoda.crediario.dto.ListaDeClientes;
import br.com.carolmoda.crediario.service.ClienteService;
import br.com.carolmoda.crediario.service.ConsultaDeClientes;
import br.com.carolmoda.shared.dto.Pagina;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/clientes")
@RequiredArgsConstructor
class ClienteController {

	private final ClienteService clientes;
	private final ConsultaDeClientes consulta;
	private final InativarCliente inativarCliente;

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

	/** Tela de clientes: a busca com família, saldo e vencido de cada uma, e os totais do topo. */
	@GetMapping("/lista")
	ListaDeClientes listar(@RequestParam(defaultValue = "") String busca,
			@RequestParam(defaultValue = "false") boolean incluirInativas,
			@RequestParam(defaultValue = "0") int pagina,
			@RequestParam(defaultValue = "20") int tamanho) {
		return consulta.listar(busca, incluirInativas, pagina, tamanho);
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
		inativarCliente.executar(id);
	}

	@PostMapping("/{id}/reativar")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void reativar(@PathVariable Long id) {
		clientes.reativar(id);
	}

}
