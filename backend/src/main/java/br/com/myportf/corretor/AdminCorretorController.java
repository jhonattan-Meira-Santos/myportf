package br.com.myportf.corretor;

import br.com.myportf.config.AppProperties;
import br.com.myportf.config.NaoEncontradoException;
import br.com.myportf.config.RegraException;
import br.com.myportf.seguranca.ConviteService;
import br.com.myportf.seguranca.Papel;
import br.com.myportf.seguranca.Usuario;
import br.com.myportf.seguranca.UsuarioRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/corretores")
class AdminCorretorController {

	private static final Set<String> SLUGS_RESERVADOS = Set.of("app", "www", "api", "admin", "painel", "midia", "mail",
			"ftp", "static", "assets");

	record NovoCorretor(@NotBlank(message = "Informe o nome") @Size(max = 120, message = "Máximo de 120 caracteres") String nome,
			@NotBlank(message = "Informe o e-mail") @Email(message = "E-mail inválido") @Size(max = 180,
					message = "Máximo de 180 caracteres") String email,
			@NotBlank(message = "Informe o endereço") @Pattern(regexp = "[a-z0-9]([a-z0-9-]{1,61}[a-z0-9])",
					message = "Use de 3 a 63 letras minúsculas, números e hífens") String slug,
			@Size(max = 30, message = "Máximo de 30 caracteres") String creci) {
	}

	record Situacao(@NotNull Boolean ativo) {
	}

	record CorretorResumo(Long id, String nome, String email, String slug, String creci, String urlVitrine,
			boolean ativo, boolean acessoAtivado) {
	}

	record CorretorCriado(CorretorResumo corretor, String linkConvite) {
	}

	record Link(String linkConvite) {
	}

	private final CorretorRepository corretores;

	private final UsuarioRepository usuarios;

	private final ConviteService convites;

	private final AppProperties props;

	private final Clock relogio;

	AdminCorretorController(CorretorRepository corretores, UsuarioRepository usuarios, ConviteService convites,
			AppProperties props, Clock relogio) {
		this.corretores = corretores;
		this.usuarios = usuarios;
		this.convites = convites;
		this.props = props;
		this.relogio = relogio;
	}

	@GetMapping
	List<CorretorResumo> listar() {
		List<Corretor> lista = corretores.findAll(Sort.by("nomeExibicao"));
		Map<Long, Usuario> porId = usuarios.findAllById(lista.stream().map(Corretor::getUsuarioId).toList())
			.stream()
			.collect(Collectors.toMap(Usuario::getId, Function.identity()));
		return lista.stream().map(c -> resumo(c, porId.get(c.getUsuarioId()))).toList();
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@Transactional
	public CorretorCriado criar(@Valid @RequestBody NovoCorretor dados) {
		String email = dados.email().trim().toLowerCase(Locale.ROOT);
		if (SLUGS_RESERVADOS.contains(dados.slug())) {
			throw new RegraException("slug", "Este endereço é reservado.");
		}
		if (corretores.existsBySlug(dados.slug())) {
			throw new RegraException("slug", "Este endereço já está em uso.");
		}
		if (usuarios.existsByEmail(email)) {
			throw new RegraException("email", "Este e-mail já está cadastrado.");
		}
		Usuario usuario = new Usuario();
		usuario.setNome(dados.nome().trim());
		usuario.setEmail(email);
		usuario.setPapel(Papel.CORRETOR);
		usuario.setCriadoEm(relogio.instant());
		usuarios.save(usuario);

		Corretor corretor = new Corretor();
		corretor.setUsuarioId(usuario.getId());
		corretor.setSlug(dados.slug());
		corretor.setNomeExibicao(usuario.getNome());
		corretor.setCreci(dados.creci());
		corretor.setCriadoEm(relogio.instant());
		corretores.save(corretor);
		return new CorretorCriado(resumo(corretor, usuario), convites.gerarLink(usuario.getId()));
	}

	@PostMapping("/{id}/convite")
	Link gerarConvite(@PathVariable Long id) {
		return new Link(convites.gerarLink(buscar(id).getUsuarioId()));
	}

	/** Suspender bloqueia o login, tira a vitrine do ar e pausa a sincronização. */
	@PutMapping("/{id}/situacao")
	@Transactional
	public CorretorResumo alterarSituacao(@PathVariable Long id, @Valid @RequestBody Situacao dados) {
		Corretor corretor = buscar(id);
		Usuario usuario = usuarios.findById(corretor.getUsuarioId()).orElseThrow();
		corretor.setAtivo(dados.ativo());
		usuario.setAtivo(dados.ativo());
		return resumo(corretor, usuario);
	}

	private Corretor buscar(Long id) {
		return corretores.findById(id).orElseThrow(() -> new NaoEncontradoException("Corretor não encontrado."));
	}

	private CorretorResumo resumo(Corretor c, Usuario u) {
		return new CorretorResumo(c.getId(), c.getNomeExibicao(), u.getEmail(), c.getSlug(), c.getCreci(),
				props.urlDoSubdominio(c.getSlug()), c.isAtivo(), u.getSenhaHash() != null);
	}

}
