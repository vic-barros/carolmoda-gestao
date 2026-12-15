package br.com.carolmoda.shared.exception;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import br.com.carolmoda.shared.dto.ErroApi;
import lombok.extern.slf4j.Slf4j;

/**
 * Tratamento global de exceções da API: converte cada exceção numa resposta {@link ErroApi}
 * com o status HTTP adequado e uma mensagem em português para a usuária.
 *
 * <p>Erros inesperados são gravados completos no log, mas a resposta mostra só uma mensagem
 * simples, sem expor detalhes internos do sistema.</p>
 */
@Slf4j
@RestControllerAdvice
class TratadorDeErros {

	static final String MENSAGEM_ERRO_INESPERADO =
			"Ocorreu um erro inesperado. Tente de novo e, se continuar, avise o suporte.";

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

	/** Ex.: /api/usuarios/abc quando o esperado é um número. */
	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	ErroApi tipoInvalido(MethodArgumentTypeMismatchException e) {
		return ErroApi.de("O valor \"" + e.getValue() + "\" não é válido para " + e.getName() + ".");
	}

	@ExceptionHandler(MaxUploadSizeExceededException.class)
	@ResponseStatus(HttpStatus.CONTENT_TOO_LARGE)
	ErroApi arquivoGrandeDemais(MaxUploadSizeExceededException e) {
		return ErroApi.de("O arquivo é grande demais (o limite é 5 MB).");
	}

	@ExceptionHandler(MissingServletRequestPartException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	ErroApi semArquivo(MissingServletRequestPartException e) {
		return ErroApi.de("Escolha o arquivo para enviar.");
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

	@ExceptionHandler(NoResourceFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	ErroApi enderecoInexistente(NoResourceFoundException e) {
		return ErroApi.de("Endereço não encontrado.");
	}

	/**
	 * O banco recusou a gravação, normalmente por um valor único repetido que escapou da
	 * validação do serviço (ex.: dois cadastros salvos ao mesmo tempo com o mesmo CPF).
	 */
	@ExceptionHandler(DataIntegrityViolationException.class)
	@ResponseStatus(HttpStatus.CONFLICT)
	ErroApi conflitoNoBanco(DataIntegrityViolationException e) {
		log.warn("Gravação recusada pelo banco: {}", e.getMostSpecificCause().getMessage());
		return ErroApi.de("Não foi possível salvar: os dados conflitam com um registro já cadastrado.");
	}

	/**
	 * Último recurso. Exceções de segurança voltam para o Spring Security tratar (401/403), e as
	 * exceções do próprio Spring MVC (método não permitido, tipo de conteúdo etc.) mantêm o status delas.
	 */
	@ExceptionHandler(Exception.class)
	ResponseEntity<ErroApi> inesperado(Exception e) throws Exception {
		if (e instanceof AccessDeniedException || e instanceof AuthenticationException) {
			throw e;
		}
		if (e instanceof ErrorResponse respostaDoSpring) {
			HttpStatusCode status = respostaDoSpring.getStatusCode();
			return ResponseEntity.status(status).body(ErroApi.de(mensagemPara(status)));
		}
		log.error("Erro inesperado ao atender a requisição", e);
		return ResponseEntity.internalServerError().body(ErroApi.de(MENSAGEM_ERRO_INESPERADO));
	}

	private static String mensagemPara(HttpStatusCode status) {
		return switch (status.value()) {
			case 405 -> "Operação não permitida neste endereço.";
			case 415 -> "Tipo de conteúdo não suportado. Envie os dados em JSON.";
			case 404 -> "Endereço não encontrado.";
			default -> status.is4xxClientError() ? "Requisição inválida." : MENSAGEM_ERRO_INESPERADO;
		};
	}

}
