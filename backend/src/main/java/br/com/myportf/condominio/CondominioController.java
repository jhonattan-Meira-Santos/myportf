package br.com.myportf.condominio;

import br.com.myportf.anuncio.AnuncioRepository;
import br.com.myportf.config.NaoEncontradoException;
import br.com.myportf.config.RegraException;
import br.com.myportf.integracao.PublicacaoService;
import br.com.myportf.seguranca.UsuarioLogado;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/painel")
class CondominioController {

	record CondominioRequest(@NotBlank(message = "Informe o nome") @Size(max = 120, message = "Máximo de 120 caracteres") String nome,
			@Size(max = 2000, message = "Máximo de 2000 caracteres") String descricao,
			@Pattern(regexp = "^$|\\d{5}-?\\d{3}", message = "CEP inválido") String cep,
			@Size(max = 160, message = "Máximo de 160 caracteres") String logradouro,
			@Size(max = 20, message = "Máximo de 20 caracteres") String numero,
			@Size(max = 100, message = "Máximo de 100 caracteres") String bairro,
			@Size(max = 100, message = "Máximo de 100 caracteres") String cidade,
			@Pattern(regexp = "^$|[A-Z]{2}", message = "UF inválida") String uf,
			@NotNull(message = "Informe as comodidades") Set<@NotNull Long> comodidades) {
	}

	record NovaComodidade(@NotBlank(message = "Informe o nome") @Size(max = 60, message = "Máximo de 60 caracteres") String nome) {
	}

	record ComodidadeDto(Long id, String nome) {
	}

	record CondominioDto(Long id, String nome, String descricao, String cep, String logradouro, String numero,
			String bairro, String cidade, String uf, List<ComodidadeDto> comodidades) {
	}

	private final CondominioRepository condominios;

	private final ComodidadeRepository comodidades;

	private final AnuncioRepository anuncios;

	private final PublicacaoService publicacoes;

	CondominioController(CondominioRepository condominios, ComodidadeRepository comodidades, AnuncioRepository anuncios,
			PublicacaoService publicacoes) {
		this.condominios = condominios;
		this.comodidades = comodidades;
		this.anuncios = anuncios;
		this.publicacoes = publicacoes;
	}

	@GetMapping("/comodidades")
	List<ComodidadeDto> listarComodidades(@AuthenticationPrincipal UsuarioLogado logado) {
		return comodidades.visiveisPara(logado.corretorId()).stream().map(CondominioController::dto).toList();
	}

	/** Se já existir uma com o mesmo nome, devolve a existente. */
	@PostMapping("/comodidades")
	ComodidadeDto criarComodidade(@AuthenticationPrincipal UsuarioLogado logado, @Valid @RequestBody NovaComodidade dados) {
		String nome = dados.nome().trim();
		return dto(comodidades.visiveisPara(logado.corretorId())
			.stream()
			.filter(c -> c.getNome().equalsIgnoreCase(nome))
			.findFirst()
			.orElseGet(() -> {
				Comodidade nova = new Comodidade();
				nova.setCorretorId(logado.corretorId());
				nova.setNome(nome);
				return comodidades.save(nova);
			}));
	}

	@GetMapping("/condominios")
	List<CondominioDto> listar(@AuthenticationPrincipal UsuarioLogado logado) {
		return condominios.findByCorretorIdOrderByNome(logado.corretorId())
			.stream()
			.map(CondominioController::dto)
			.toList();
	}

	@GetMapping("/condominios/{id}")
	CondominioDto ver(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id) {
		return dto(buscar(id, logado));
	}

	@PostMapping("/condominios")
	@ResponseStatus(HttpStatus.CREATED)
	@Transactional
	public CondominioDto criar(@AuthenticationPrincipal UsuarioLogado logado, @Valid @RequestBody CondominioRequest dados) {
		Condominio condominio = new Condominio();
		condominio.setCorretorId(logado.corretorId());
		preencher(condominio, dados);
		return dto(condominios.save(condominio));
	}

	@PutMapping("/condominios/{id}")
	@Transactional
	public CondominioDto editar(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id,
			@Valid @RequestBody CondominioRequest dados) {
		Condominio condominio = buscar(id, logado);
		preencher(condominio, dados);
		// O nome e o lazer do condomínio aparecem nos posts.
		anuncios.idsPorCondominio(id).forEach(publicacoes::agendarEdicao);
		return dto(condominio);
	}

	@DeleteMapping("/condominios/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Transactional
	public void excluir(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id) {
		Condominio condominio = buscar(id, logado);
		if (!anuncios.idsPorCondominio(id).isEmpty()) {
			throw new RegraException("Há anúncios vinculados a este condomínio. Desvincule-os antes de excluir.");
		}
		condominios.delete(condominio);
	}

	private Condominio buscar(Long id, UsuarioLogado logado) {
		return condominios.findByIdAndCorretorId(id, logado.corretorId())
			.orElseThrow(() -> new NaoEncontradoException("Condomínio não encontrado."));
	}

	private void preencher(Condominio c, CondominioRequest dados) {
		c.setNome(dados.nome().trim());
		c.setDescricao(dados.descricao());
		c.setCep(dados.cep());
		c.setLogradouro(dados.logradouro());
		c.setNumero(dados.numero());
		c.setBairro(dados.bairro());
		c.setCidade(dados.cidade());
		c.setUf(dados.uf());
		List<Comodidade> escolhidas = dados.comodidades().isEmpty() ? List.of()
				: comodidades.visiveisPara(c.getCorretorId(), dados.comodidades());
		if (escolhidas.size() != dados.comodidades().size()) {
			throw new RegraException("comodidades", "Comodidade não encontrada.");
		}
		c.setComodidades(new LinkedHashSet<>(escolhidas));
	}

	private static ComodidadeDto dto(Comodidade c) {
		return new ComodidadeDto(c.getId(), c.getNome());
	}

	private static CondominioDto dto(Condominio c) {
		return new CondominioDto(c.getId(), c.getNome(), c.getDescricao(), c.getCep(), c.getLogradouro(), c.getNumero(),
				c.getBairro(), c.getCidade(), c.getUf(), c.getComodidades().stream().map(CondominioController::dto).toList());
	}

}
