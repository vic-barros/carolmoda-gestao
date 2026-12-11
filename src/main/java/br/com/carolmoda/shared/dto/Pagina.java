package br.com.carolmoda.shared.dto;

import java.util.List;
import java.util.function.Function;

import org.springframework.data.domain.Page;

/**
 * Resultado paginado devolvido pela API, num formato estável para o frontend.
 */
public record Pagina<T>(List<T> itens, int pagina, int tamanho, long total, int totalDePaginas) {

	public static <E, T> Pagina<T> de(Page<E> page, Function<E, T> conversor) {
		return new Pagina<>(page.getContent().stream().map(conversor).toList(), page.getNumber(), page.getSize(),
				page.getTotalElements(), page.getTotalPages());
	}

}
