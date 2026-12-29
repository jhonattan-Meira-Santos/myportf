package br.com.myportf.seguranca;

import br.com.myportf.config.AppProperties;
import java.time.Clock;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
class PrimeiroAdmin implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(PrimeiroAdmin.class);

	private final UsuarioRepository usuarios;

	private final PasswordEncoder encoder;

	private final AppProperties props;

	private final Clock relogio;

	PrimeiroAdmin(UsuarioRepository usuarios, PasswordEncoder encoder, AppProperties props, Clock relogio) {
		this.usuarios = usuarios;
		this.encoder = encoder;
		this.props = props;
		this.relogio = relogio;
	}

	@Override
	public void run(ApplicationArguments args) {
		if (usuarios.existsByPapel(Papel.ADMIN)) {
			return;
		}
		if (props.adminEmail().isBlank() || props.adminSenha().length() < 8) {
			log.warn("Nenhum administrador existe. Defina ADMIN_EMAIL e ADMIN_SENHA (mínimo 8 caracteres) e reinicie.");
			return;
		}
		Usuario admin = new Usuario();
		admin.setNome("Administrador");
		admin.setEmail(props.adminEmail().trim().toLowerCase(Locale.ROOT));
		admin.trocarSenha(encoder.encode(props.adminSenha()));
		admin.setPapel(Papel.ADMIN);
		admin.setCriadoEm(relogio.instant());
		usuarios.save(admin);
		log.info("Administrador inicial criado");
	}

}
