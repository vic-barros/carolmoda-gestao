package br.com.carolmoda.seguranca.internal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.carolmoda.seguranca.UsuarioService;

/**
 * Cria a primeira usuária quando o sistema ainda não tem nenhuma, a partir das variáveis
 * PRIMEIRA_USUARIA_NOME, PRIMEIRA_USUARIA_LOGIN e PRIMEIRA_USUARIA_SENHA. Depois disso as
 * variáveis podem ser apagadas: as demais usuárias são cadastradas pelo próprio sistema.
 *
 * <p>Não roda no perfil {@code test}: os testes criam as próprias usuárias e não podem
 * depender das variáveis de ambiente da máquina.</p>
 */
@Component
@Profile("!test")
class PrimeiraUsuaria implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(PrimeiraUsuaria.class);

	private final UsuarioService usuarios;
	private final String nome;
	private final String login;
	private final String senha;

	PrimeiraUsuaria(UsuarioService usuarios,
			@Value("${PRIMEIRA_USUARIA_NOME:}") String nome,
			@Value("${PRIMEIRA_USUARIA_LOGIN:}") String login,
			@Value("${PRIMEIRA_USUARIA_SENHA:}") String senha) {
		this.usuarios = usuarios;
		this.nome = nome;
		this.login = login;
		this.senha = senha;
	}

	@Override
	public void run(ApplicationArguments args) {
		if (usuarios.existeAlguma()) {
			return;
		}
		if (login.isBlank() || senha.isBlank()) {
			log.warn("Nenhuma usuária cadastrada. Defina PRIMEIRA_USUARIA_LOGIN e PRIMEIRA_USUARIA_SENHA "
					+ "(e opcionalmente PRIMEIRA_USUARIA_NOME) e reinicie a aplicação para criar a primeira.");
			return;
		}
		usuarios.criar(nome.isBlank() ? login : nome, login, senha);
		log.info("Primeira usuária \"{}\" criada. As variáveis PRIMEIRA_USUARIA_* já podem ser removidas.", login);
	}

}
