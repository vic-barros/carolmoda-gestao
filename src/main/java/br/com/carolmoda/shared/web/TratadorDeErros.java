package br.com.carolmoda.shared.web;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import br.com.carolmoda.shared.RecursoNaoEncontradoException;
import br.com.carolmoda.shared.RegraDeNegocioException;

/**
 * Converte as exceções em respostas {@link ErroApi} com o status HTTP adequado.
 */
@RestControllerAdvice
class TratadorDeErros {

	@ExceptionHandler(MethodArgumentNotValidException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	ErroApi validacao(MethodArgumentNotValidException e) {
		Map<String, String> campos = new LinkedHashMap<>();
		e.getBindingResult().getFieldErrors()
				.forEach(erro -> campos.putIfAbsent(erro.getField(), erro.getDefaultMessage()));
		return new ErroApi("Confira os campos destacados.", campos);
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	ErroApi corpoInvalido(HttpMessageNotReadableException e) {
		return ErroApi.de("Os dados enviados estão em um formato inválido.");
	}

	@ExceptionHandler(RegraDeNegocioException.class)
	@ResponseStatus(HttpStatus.UNPROCESSABLE_CONTENT)
	ErroApi regraDeNegocio(RegraDeNegocioException e) {
		return ErroApi.de(e.getMessage());
	}

	@ExceptionHandler(RecursoNaoEncontradoException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	ErroApi naoEncontrado(RecursoNaoEncontradoException e) {
		return ErroApi.de(e.getMessage());
	}

}
