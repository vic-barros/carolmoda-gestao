package br.com.carolmoda.relatorios.controller;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.carolmoda.crediario.dto.ContasAReceber;
import br.com.carolmoda.relatorios.dto.AnoDeVendas;
import br.com.carolmoda.relatorios.dto.DiaDeVendas;
import br.com.carolmoda.relatorios.dto.MesDeVendas;
import br.com.carolmoda.relatorios.dto.MovimentoDetalhado;
import br.com.carolmoda.relatorios.dto.MovimentoFinanceiro;
import br.com.carolmoda.relatorios.dto.RelatorioDeVendas;
import br.com.carolmoda.relatorios.service.DashboardService;
import br.com.carolmoda.relatorios.service.ExportacaoDoMovimento;
import br.com.carolmoda.relatorios.service.RelatorioService;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/relatorios")
@RequiredArgsConstructor
class RelatorioController {

	private static final MediaType EXCEL = MediaType
			.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

	private final DashboardService dashboard;
	private final RelatorioService relatorios;
	private final ExportacaoDoMovimento exportacao;

	private final Clock relogio;

	/** Tela inicial: o dia ({@code ?data=2026-12-12}; sem a data, hoje) (RF58). */
	@GetMapping("/dashboard/dia")
	DiaDeVendas dia(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
		return dashboard.dia(data != null ? data : LocalDate.now(relogio));
	}

	/** O mês, com calendário e comparativos ({@code ?ano=2026&mes=12}; sem eles, o mês atual) (RF59–RF61). */
	@GetMapping("/dashboard/mes")
	MesDeVendas mes(@RequestParam(required = false) Integer ano, @RequestParam(required = false) Integer mes) {
		LocalDate hoje = LocalDate.now(relogio);
		return dashboard.mes(ano != null ? ano : hoje.getYear(), mes != null ? mes : hoje.getMonthValue());
	}

	/** Evolução no ano ({@code ?ano=2026}; sem ele, o ano atual) (RF62). */
	@GetMapping("/dashboard/ano")
	AnoDeVendas ano(@RequestParam(required = false) Integer ano) {
		return dashboard.ano(ano != null ? ano : LocalDate.now(relogio).getYear());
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
	/** Movimento separado por dia, com cada lançamento e o total do período. */
	@GetMapping("/movimento/detalhado")
	MovimentoDetalhado movimentoDetalhado(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
		return relatorios.movimentoDetalhado(de, ate);
	}

	/** O movimento em PDF. Abre no navegador (inline), de onde dá para imprimir ou salvar. */
	@GetMapping("/movimento.pdf")
	ResponseEntity<byte[]> movimentoEmPdf(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
		return arquivo(exportacao.pdf(relatorios.movimentoDetalhado(de, ate)), MediaType.APPLICATION_PDF,
				ContentDisposition.inline().filename(ExportacaoDoMovimento.nomeDoArquivo(de, ate, "pdf")).build());
	}

	/** O movimento em Excel: aba com o resumo por dia e aba com cada lançamento. */
	@GetMapping("/movimento.xlsx")
	ResponseEntity<byte[]> movimentoEmExcel(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
		return arquivo(exportacao.excel(relatorios.movimentoDetalhado(de, ate)), EXCEL,
				ContentDisposition.attachment().filename(ExportacaoDoMovimento.nomeDoArquivo(de, ate, "xlsx")).build());
	}

	private static ResponseEntity<byte[]> arquivo(byte[] conteudo, MediaType tipo, ContentDisposition disposicao) {
		return ResponseEntity.ok().contentType(tipo).header(HttpHeaders.CONTENT_DISPOSITION, disposicao.toString())
				.body(conteudo);
	}

	@GetMapping("/contas-a-receber")
	ContasAReceber contasAReceber() {
		return relatorios.contasAReceber();
	}

}
