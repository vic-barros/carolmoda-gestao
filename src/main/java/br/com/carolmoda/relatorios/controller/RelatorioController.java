package br.com.carolmoda.relatorios.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.carolmoda.crediario.dto.ContasAReceber;
import br.com.carolmoda.relatorios.dto.AnoDeVendas;
import br.com.carolmoda.relatorios.dto.DiaDeVendas;
import br.com.carolmoda.relatorios.dto.MesDeVendas;
import br.com.carolmoda.relatorios.dto.MovimentoFinanceiro;
import br.com.carolmoda.relatorios.dto.RelatorioDeVendas;
import br.com.carolmoda.relatorios.service.DashboardService;
import br.com.carolmoda.relatorios.service.RelatorioService;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/relatorios")
@RequiredArgsConstructor
class RelatorioController {

	private final DashboardService dashboard;
	private final RelatorioService relatorios;

	/** Tela inicial: o dia ({@code ?data=2026-12-12}; sem a data, hoje) (RF58). */
	@GetMapping("/dashboard/dia")
	DiaDeVendas dia(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
		return dashboard.dia(data != null ? data : LocalDate.now());
	}

	/** O mês, com calendário e comparativos ({@code ?ano=2026&mes=12}; sem eles, o mês atual) (RF59–RF61). */
	@GetMapping("/dashboard/mes")
	MesDeVendas mes(@RequestParam(required = false) Integer ano, @RequestParam(required = false) Integer mes) {
		LocalDate hoje = LocalDate.now();
		return dashboard.mes(ano != null ? ano : hoje.getYear(), mes != null ? mes : hoje.getMonthValue());
	}

	/** Evolução no ano ({@code ?ano=2026}; sem ele, o ano atual) (RF62). */
	@GetMapping("/dashboard/ano")
	AnoDeVendas ano(@RequestParam(required = false) Integer ano) {
		return dashboard.ano(ano != null ? ano : LocalDate.now().getYear());
	}

	/** Vendas por período, forma e vendedora (RF31). */
	@GetMapping("/vendas")
	RelatorioDeVendas vendas(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
		return relatorios.vendas(de, ate);
	}

	/** Movimento financeiro do período (RF32). */
	@GetMapping("/movimento")
	MovimentoFinanceiro movimento(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
		return relatorios.movimento(de, ate);
	}

	/** Contas a receber do crediário hoje (RF33). */
	@GetMapping("/contas-a-receber")
	ContasAReceber contasAReceber() {
		return relatorios.contasAReceber();
	}

}
