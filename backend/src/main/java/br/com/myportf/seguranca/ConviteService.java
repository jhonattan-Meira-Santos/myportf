package br.com.myportf.seguranca;

import br.com.myportf.config.AppProperties;
import br.com.myportf.config.NaoEncontradoException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Link de uso único para definir a senha: serve para o primeiro acesso e para recuperação. */
@Service
public class ConviteService {

	private static final Duration VALIDADE = Duration.ofDays(7);

	private final ConviteRepository convites;

	private final UsuarioRepository usuarios;

	private final PasswordEncoder encoder;

	private final AppProperties props;

	private final Clock relogio;

	private final SecureRandom aleatorio = new SecureRandom();

	public ConviteService(ConviteRepository convites, UsuarioRepository usuarios, PasswordEncoder encoder,
			AppProperties props, Clock relogio) {
		this.convites = convites;
		this.usuarios = usuarios;
		this.encoder = encoder;
		this.props = props;
		this.relogio = relogio;
	}

	/** Gera um novo link e invalida os anteriores do mesmo usuário. */
	@Transactional
	public String gerarLink(Long usuarioId) {
		convites.deleteByUsuarioId(usuarioId);
		byte[] bytes = new byte[32];
		aleatorio.nextBytes(bytes);
		String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
		Convite convite = new Convite();
		convite.setUsuarioId(usuarioId);
		convite.setTokenHash(hash(token));
		convite.setExpiraEm(relogio.instant().plus(VALIDADE));
		convites.save(convite);
		return props.urlPainel() + "/convite/" + token;
	}

	@Transactional(readOnly = true)
	public Usuario consultar(String token) {
		return usuarioDo(convites.findByTokenHash(hash(token)).orElseThrow(ConviteService::invalido));
	}

	@Transactional
	public void aceitar(String token, String senha) {
		Convite convite = convites.findWithLockByTokenHash(hash(token)).orElseThrow(ConviteService::invalido);
		usuarioDo(convite).trocarSenha(encoder.encode(senha));
		convite.setUsadoEm(relogio.instant());
	}

	private Usuario usuarioDo(Convite convite) {
		if (convite.getUsadoEm() != null || convite.getExpiraEm().isBefore(relogio.instant())) {
			throw invalido();
		}
		return usuarios.findById(convite.getUsuarioId()).filter(Usuario::isAtivo).orElseThrow(ConviteService::invalido);
	}

	private static NaoEncontradoException invalido() {
		return new NaoEncontradoException("Este link é inválido, já foi usado ou expirou. Peça um novo ao administrador.");
	}

	private static String hash(String token) {
		try {
			return HexFormat.of()
				.formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

}
