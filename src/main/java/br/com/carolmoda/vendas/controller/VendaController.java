package br.com.carolmoda.vendas.controller;

import java.time.Clock;
import java.time.LocalDate;

import jakarta.validation.Valid;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.carolmoda.vendas.casodeuso.CancelarVenda;
import br.com.carolmoda.vendas.casodeuso.DevolverVenda;
import br.com.carolmoda.vendas.casodeuso.RegistrarVenda;
import br.com.carolmoda.vendas.dto.CancelamentoDeVenda;
import br.com.carolmoda.vendas.dto.ComprovanteDeVenda;
import br.com.carolmoda.vendas.dto.DevolucaoResumo;
import br.com.carolmoda.vendas.dto.NovaDevolucao;
import br.com.carolmoda.vendas.dto.NovaVenda;
import br.com.carolmoda.vendas.dto.VendaResumo;
import br.com.carolmoda.vendas.dto.VendasDoDia;
import br.com.carolmoda.vendas.service.ConsultaDeVendas;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/vendas")
@RequiredArgsConstructor
class VendaController {

	private final ConsultaDeVendas vendas;
	private final RegistrarVenda registrarVenda;
	private final CancelarVenda cancelarVenda;
	private final DevolverVenda devolverVenda;

	private final Clock relogio;

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	VendaResumo registrar(@Valid @RequestBody NovaVenda nova) {
		return registrarVenda.executar(nova);
	}

	/** Vendas de um dia ({@code ?data=2027-01-12}); sem a data, as de hoje. */
	@GetMapping
	VendasDoDia doDia(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
		return vendas.doDia(data != null ? data : LocalDate.now(relogio));
	}

	@GetMapping("/{id}")
	VendaResumo obter(@PathVariable Long id) {
		return vendas.obter(id);
	}

	/** Comprovante não fiscal da venda (RF16): dados para a impressão e o texto para o WhatsApp. */
	@GetMapping("/{id}/comprovante")
	ComprovanteDeVenda comprovante(@PathVariable Long id) {
		return vendas.comprovante(id);
	}

	/** Devolução de parte ou de toda a venda, em dinheiro ou em crédito para a cliente (RF15). */
	@PostMapping("/{id}/devolucoes")
	@ResponseStatus(HttpStatus.CREATED)
	DevolucaoResumo devolver(@PathVariable Long id, @Valid @RequestBody NovaDevolucao devolucao) {
		return devolverVenda.executar(id, devolucao);
	}

	@PostMapping("/{id}/cancelar")
	VendaResumo cancelar(@PathVariable Long id, @Valid @RequestBody CancelamentoDeVenda cancelamento) {
		return cancelarVenda.executar(id, cancelamento.motivo());
	}

}
