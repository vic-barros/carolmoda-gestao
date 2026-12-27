package br.com.carolmoda.seguranca.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.carolmoda.seguranca.dto.UsuarioResumo;
import br.com.carolmoda.seguranca.model.Usuario;
import br.com.carolmoda.seguranca.repository.UsuarioRepository;
import br.com.carolmoda.shared.exception.RecursoNaoEncontradoException;
import br.com.carolmoda.shared.exception.RegraDeNegocioException;
import lombok.RequiredArgsConstructor;

/**
 * Cadastro das usuárias (RF48). Todas têm acesso total, então qualquer usuária logada
 * pode cadastrar, desativar ou redefinir a senha de outra.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class UsuarioService {

	public static final int TAMANHO_MINIMO_SENHA = 6;

	private final UsuarioRepository usuarios;
	private final PasswordEncoder codificador;

	private final Clock relogio;

	@Transactional(readOnly = true)
	public List<UsuarioResumo> listar() {
		return usuarios.findAllByOrderByNomeAsc().stream().map(UsuarioService::resumo).toList();
	}

	/** Nome da usuária para comprovantes e relatórios; "—" se o id não existir. */
	@Transactional(readOnly = true)
	public String nome(Long idUsuaria) {
		return usuarios.findById(idUsuaria).map(Usuario::getNome).orElse("—");
	}

	@Transactional(readOnly = true)
	public boolean existeAlguma() {
		return usuarios.count() > 0;
	}

	public UsuarioResumo criar(String nome, String login, String senha) {
		String loginNormalizado = Usuario.normalizarLogin(login);
		if (usuarios.existsByLogin(loginNormalizado)) {
			throw new RegraDeNegocioException("Já existe uma usuária com o login \"" + loginNormalizado + "\".");
		}
		validarSenha(senha);
		Usuario usuario = usuarios.save(new Usuario(nome, loginNormalizado, codificador.encode(senha), LocalDateTime.now(relogio)));
		return resumo(usuario);
	}

	/** A própria usuária troca a senha, confirmando a senha atual. */
	public void alterarMinhaSenha(Long idUsuaria, String senhaAtual, String novaSenha) {
		Usuario usuario = buscar(idUsuaria);
		if (!codificador.matches(senhaAtual, usuario.getSenhaHash())) {
			throw new RegraDeNegocioException("A senha atual não confere.");
		}
		validarSenha(novaSenha);
		usuario.alterarSenha(codificador.encode(novaSenha));
	}

	/** Outra usuária redefine a senha de quem esqueceu. */
	public void redefinirSenha(Long idUsuaria, String novaSenha) {
		validarSenha(novaSenha);
		buscar(idUsuaria).alterarSenha(codificador.encode(novaSenha));
	}

	public void desativar(Long idUsuaria, Long idQuemDesativa) {
		if (idUsuaria.equals(idQuemDesativa)) {
			throw new RegraDeNegocioException("Você não pode desativar o seu próprio acesso.");
		}
		List<Usuario> ativas = usuarios.travarAtivas();
		Usuario usuario = buscar(idUsuaria);
		if (usuario.isAtivo() && ativas.size() <= 1) {
			throw new RegraDeNegocioException("O sistema precisa ter pelo menos uma usuária ativa.");
		}
		usuario.desativar();
	}

	/** Se a usuária continua com acesso (a cada requisição, para quem foi desativada sair na hora). */
	@Transactional(readOnly = true)
	public boolean estaAtiva(Long idUsuaria) {
		return usuarios.existsByIdAndAtivoTrue(idUsuaria);
	}

	public void ativar(Long idUsuaria) {
		buscar(idUsuaria).ativar();
	}

	private Usuario buscar(Long id) {
		return usuarios.findById(id)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Usuária não encontrada."));
	}

	private static void validarSenha(String senha) {
		if (senha == null || senha.strip().length() < TAMANHO_MINIMO_SENHA) {
			throw new RegraDeNegocioException("A senha precisa ter pelo menos " + TAMANHO_MINIMO_SENHA + " caracteres.");
		}
	}

	private static UsuarioResumo resumo(Usuario u) {
		return new UsuarioResumo(u.getId(), u.getNome(), u.getLogin(), u.isAtivo(), u.getCriadoEm());
	}

}
