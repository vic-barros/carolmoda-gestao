package br.com.carolmoda.infra.config;

import java.io.IOException;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

/**
 * Serve as telas do React (build do frontend em {@code classpath:/static}).
 * <p>
 * Endereços de tela como {@code /caixa} ou {@code /clientes/12} não são arquivos: recebem o {@code index.html}
 * e o React mostra a tela certa. Arquivos que não existem (ex.: {@code /assets/x.js}) e qualquer {@code /api/...}
 * sem controller continuam respondendo 404.
 */
@Configuration
class ConfiguracaoDasTelas implements WebMvcConfigurer {

	private static final Resource INDEX = new ClassPathResource("static/index.html");

	@Override
	public void addResourceHandlers(ResourceHandlerRegistry registro) {
		registro.addResourceHandler("/**")
				.addResourceLocations("classpath:/static/")
				.resourceChain(true)
				.addResolver(new PathResourceResolver() {
					@Override
					protected Resource getResource(String caminho, Resource local) throws IOException {
						Resource arquivo = local.createRelative(caminho);
						if (arquivo.exists() && arquivo.isReadable()) {
							return arquivo;
						}
						boolean ehTela = !caminho.startsWith("api/") && !caminho.contains(".");
						return ehTela && INDEX.exists() ? INDEX : null;
					}
				});
	}

}
