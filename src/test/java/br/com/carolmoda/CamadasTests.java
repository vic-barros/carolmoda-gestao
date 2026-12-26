package br.com.carolmoda;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.data.repository.Repository;
import org.springframework.stereotype.Service;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Quem pode chamar quem (seção 10 do guia de JPA): cada repositório tem um único service de domínio como dono, e
 * services de domínio não se chamam na horizontal. Casos de uso ({@code casodeuso}) orquestram; consultas
 * ({@code Consulta...}, {@code ...NoCaixa}) só leem e podem ler os repositórios do próprio módulo.
 */
class CamadasTests {

	/** Services que orquestram e por isso ficam em {@code service}: são chamados por outro módulo. */
	private static final Set<String> ORQUESTRADORES_EM_SERVICE = Set.of("ImportacaoDoCrediario", "ImportacaoService",
			"GatilhosDeBackup");

	/** Dependências de infraestrutura que qualquer service pode ter. */
	private static final Set<String> PERMITIDAS = Set.of("UsuarioAtual");

	@Test
	void servicosDeDominioNaoChamamOutrosServicos() throws Exception {
		List<String> problemas = new ArrayList<>();
		for (Class<?> c : servicos()) {
			if (!ehDominio(c)) {
				continue;
			}
			for (Class<?> dep : dependencias(c)) {
				if (dep.isAnnotationPresent(Service.class) && !PERMITIDAS.contains(dep.getSimpleName())) {
					problemas.add(c.getSimpleName() + " usa " + dep.getSimpleName());
				}
			}
		}
		assertThat(problemas).as("service de domínio chamando outro service: crie um caso de uso").isEmpty();
	}

	@Test
	void cadaRepositorioTemUmDonoSo() throws Exception {
		Map<String, List<String>> donos = new HashMap<>();
		for (Class<?> c : servicos()) {
			if (!ehDominio(c)) {
				continue;
			}
			for (Class<?> dep : dependencias(c)) {
				if (Repository.class.isAssignableFrom(dep)) {
					donos.computeIfAbsent(dep.getSimpleName(), k -> new ArrayList<>()).add(c.getSimpleName());
				}
			}
		}
		assertThat(donos.entrySet().stream().filter(e -> e.getValue().size() > 1).map(Object::toString).toList())
				.as("repositório usado por mais de um service de domínio").isEmpty();
	}

	@Test
	void casosDeUsoNaoUsamRepositorio() throws Exception {
		List<String> problemas = new ArrayList<>();
		for (Class<?> c : servicos()) {
			if (c.getPackageName().endsWith(".casodeuso")) {
				dependencias(c).stream().filter(Repository.class::isAssignableFrom)
						.forEach(dep -> problemas.add(c.getSimpleName() + " usa " + dep.getSimpleName()));
			}
		}
		assertThat(problemas).as("caso de uso falando direto com repositório").isEmpty();
	}

	private static boolean ehDominio(Class<?> c) {
		String nome = c.getSimpleName();
		return c.getPackageName().endsWith(".service") && !nome.startsWith("Consulta") && !nome.endsWith("NoCaixa")
				&& !ORQUESTRADORES_EM_SERVICE.contains(nome) && !nome.equals("DashboardService")
				&& !nome.equals("RelatorioService") && !nome.equals("ExportacaoDoMovimento");
	}

	private static List<Class<?>> dependencias(Class<?> c) {
		return Stream.of(c.getDeclaredConstructors()).max((a, b) -> a.getParameterCount() - b.getParameterCount())
				.map(Constructor::getParameterTypes).map(List::of).orElse(List.of());
	}

	private static List<Class<?>> servicos() throws ClassNotFoundException {
		var scanner = new ClassPathScanningCandidateComponentProvider(false);
		scanner.addIncludeFilter(new AnnotationTypeFilter(Service.class));
		List<Class<?>> lista = new ArrayList<>();
		for (var bean : scanner.findCandidateComponents("br.com.carolmoda")) {
			lista.add(Class.forName(bean.getBeanClassName()));
		}
		assertThat(lista).isNotEmpty();
		return lista;
	}

}
