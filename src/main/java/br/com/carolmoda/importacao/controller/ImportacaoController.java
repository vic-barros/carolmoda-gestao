package br.com.carolmoda.importacao.controller;

import java.io.IOException;
import java.util.List;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import br.com.carolmoda.importacao.dto.ConferenciaDaImportacao;
import br.com.carolmoda.importacao.dto.ImportacaoResumo;
import br.com.carolmoda.importacao.service.ImportacaoService;
import br.com.carolmoda.importacao.service.PlanilhaModelo;
import lombok.RequiredArgsConstructor;

/**
 * Importação das fichas do crediário em papel (RF37). A tela envia o arquivo duas vezes: primeiro para
 * conferir (não grava nada) e, depois que a usuária vê o resultado, para importar.
 */
@RestController
@RequestMapping("/api/importacao")
@RequiredArgsConstructor
class ImportacaoController {

	private final ImportacaoService importacao;
	private final PlanilhaModelo modelo;

	@PostMapping(path = "/conferencia", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	ConferenciaDaImportacao conferir(@RequestParam("arquivo") MultipartFile arquivo) throws IOException {
		return importacao.conferir(arquivo.getOriginalFilename(), arquivo.getBytes());
	}

	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	ImportacaoResumo importar(@RequestParam("arquivo") MultipartFile arquivo) throws IOException {
		return importacao.importar(arquivo.getOriginalFilename(), arquivo.getBytes());
	}

	/** A planilha modelo, para preencher no Excel (a primeira aba é a que a importação lê). */
	@GetMapping("/modelo.xlsx")
	ResponseEntity<byte[]> modelo() {
		return ResponseEntity.ok()
				.contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
				.header(HttpHeaders.CONTENT_DISPOSITION,
						ContentDisposition.attachment().filename(PlanilhaModelo.NOME_DO_ARQUIVO).build().toString())
				.body(modelo.gerar());
	}

	@GetMapping
	List<ImportacaoResumo> listar() {
		return importacao.listar();
	}

}
