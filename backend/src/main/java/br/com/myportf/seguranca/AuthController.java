package br.com.myportf.seguranca;

import br.com.myportf.config.NaoEncontradoException;
import br.com.myportf.config.RegraException;
import br.com.myportf.corretor.Corretor;
import br.com.myportf.corretor.CorretorRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
class AuthController {

	/** O BCrypt considera só os primeiros 72 bytes. */
	private static final int SENHA_MAXIMA = 72;

	record Login(@NotBlank(message = "Informe o e-mail") String email,
			@NotBlank(message = "Informe a senha") @Size(max = SENHA_MAXIMA, message = "Senha muito longa") String senha) {
	}

	record NovaSenha(@NotBlank(message = "Informe a senha") @Size(min = 8, max = SENHA_MAXIMA,
			message = "Use de 8 a 72 caracteres") String senha) {
	}

	record TrocaSenha(@NotBlank(message = "Informe a senha atual") String atual,
			@NotBlank(message = "Informe a nova senha") @Size(min = 8, max = SENHA_MAXIMA,
					message = "Use de 8 a 72 caracteres") String nova) {
	}

	record Sessao(String nome, Papel papel) {
	}

	record DadosConvite(String nome, String email) {
	}

	private final UsuarioRepository usuarios;

	private final CorretorRepository corretores;

	private final ConviteService convites;

	private final PasswordEncoder encoder;

	private final SecurityContextRepository contextos;

	private final LimitadorDeLogin limitador;

	/** Comparado quando o e-mail não existe, para o tempo de resposta não revelar quais existem. */
	private final String hashFalso;

	AuthController(UsuarioRepository usuarios, CorretorRepository corretores, ConviteService convites,
			PasswordEncoder encoder, SecurityContextRepository contextos, LimitadorDeLogin limitador) {
		this.usuarios = usuarios;
		this.corretores = corretores;
		this.convites = convites;
		this.encoder = encoder;
		this.contextos = contextos;
		this.limitador = limitador;
		this.hashFalso = encoder.encode("senha-inexistente");
	}

	/** Sem sessão responde vazio. Ler o token garante que o cookie CSRF seja enviado. */
	@GetMapping("/sessao")
	Sessao sessao(@AuthenticationPrincipal UsuarioLogado logado, CsrfToken csrf) {
		csrf.getToken();
		return logado == null ? new Sessao(null, null) : new Sessao(logado.nome(), logado.papel());
	}

	@PostMapping("/login")
	Sessao login(@Valid @RequestBody Login dados, HttpServletRequest request, HttpServletResponse response) {
		String email = dados.email().trim().toLowerCase(Locale.ROOT);
		String ip = request.getRemoteAddr();
		limitador.verificar(email, ip);
		Usuario usuario = usuarios.findByEmail(email).orElse(null);
		String hash = usuario == null || usuario.getSenhaHash() == null ? hashFalso : usuario.getSenhaHash();
		boolean senhaCerta = encoder.matches(dados.senha(), hash);
		if (usuario == null || usuario.getSenhaHash() == null || !senhaCerta || !usuario.isAtivo()) {
			limitador.registrarFalha(email, ip);
			throw new BadCredentialsException("E-mail ou senha incorretos.");
		}
		limitador.limpar(email, ip);
		return iniciarSessao(usuario, request, response);
	}

	@PostMapping("/logout")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void logout(HttpServletRequest request) {
		SecurityContextHolder.clearContext();
		var sessao = request.getSession(false);
		if (sessao != null) {
			sessao.invalidate();
		}
	}

	@GetMapping("/convite/{token}")
	DadosConvite convite(@PathVariable String token) {
		Usuario usuario = convites.consultar(token);
		return new DadosConvite(usuario.getNome(), usuario.getEmail());
	}

	@PostMapping("/convite/{token}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void aceitarConvite(@PathVariable String token, @Valid @RequestBody NovaSenha dados) {
		convites.aceitar(token, dados.senha());
	}

	@PutMapping("/senha")
	Sessao trocarSenha(@AuthenticationPrincipal UsuarioLogado logado, @Valid @RequestBody TrocaSenha dados,
			HttpServletRequest request, HttpServletResponse response) {
		Usuario usuario = usuarios.findById(logado.id())
			.orElseThrow(() -> new NaoEncontradoException("Usuário não encontrado."));
		if (!encoder.matches(dados.atual(), usuario.getSenhaHash())) {
			throw new RegraException("atual", "A senha atual não confere.");
		}
		usuario.trocarSenha(encoder.encode(dados.nova()));
		return iniciarSessao(usuarios.save(usuario), request, response);
	}

	private Sessao iniciarSessao(Usuario usuario, HttpServletRequest request, HttpServletResponse response) {
		Long corretorId = corretores.findByUsuarioId(usuario.getId()).map(Corretor::getId).orElse(null);
		UsuarioLogado logado = new UsuarioLogado(usuario.getId(), usuario.getNome(), usuario.getPapel(), corretorId,
				usuario.getVersaoSenha());
		// Troca o identificador da sessão para impedir fixação.
		request.getSession(true);
		request.changeSessionId();
		SecurityContext contexto = SecurityContextHolder.createEmptyContext();
		contexto.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(logado, null,
				List.of(new SimpleGrantedAuthority("ROLE_" + usuario.getPapel()))));
		SecurityContextHolder.setContext(contexto);
		contextos.saveContext(contexto, request, response);
		return new Sessao(logado.nome(), logado.papel());
	}

}
