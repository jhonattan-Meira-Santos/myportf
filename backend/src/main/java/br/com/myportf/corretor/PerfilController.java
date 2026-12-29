package br.com.myportf.corretor;

import br.com.myportf.config.AppProperties;
import br.com.myportf.foto.FotoArmazenamento;
import br.com.myportf.seguranca.UsuarioLogado;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/painel/perfil")
class PerfilController {

	record PerfilRequest(
			@NotBlank(message = "Informe o nome") @Size(max = 120, message = "Máximo de 120 caracteres") String nomeExibicao,
			@Size(max = 30, message = "Máximo de 30 caracteres") String creci,
			@Pattern(regexp = "^$|\\d{10,15}", message = "Use só números, com DDD") String whatsapp,
			@Size(max = 1000, message = "Máximo de 1000 caracteres") String bio) {
	}

	record Perfil(String nomeExibicao, String creci, String whatsapp, String bio, String foto, String slug,
			String urlVitrine) {
	}

	private final CorretorRepository corretores;

	private final FotoArmazenamento fotos;

	private final AppProperties props;

	PerfilController(CorretorRepository corretores, FotoArmazenamento fotos, AppProperties props) {
		this.corretores = corretores;
		this.fotos = fotos;
		this.props = props;
	}

	@GetMapping
	Perfil ver(@AuthenticationPrincipal UsuarioLogado logado) {
		return perfil(corretores.findById(logado.corretorId()).orElseThrow());
	}

	@PutMapping
	@Transactional
	public Perfil salvar(@AuthenticationPrincipal UsuarioLogado logado, @Valid @RequestBody PerfilRequest dados) {
		Corretor corretor = corretores.findById(logado.corretorId()).orElseThrow();
		corretor.setNomeExibicao(dados.nomeExibicao().trim());
		corretor.setCreci(dados.creci());
		corretor.setWhatsapp(dados.whatsapp());
		corretor.setBio(dados.bio());
		return perfil(corretor);
	}

	@PostMapping("/foto")
	@Transactional
	public Perfil trocarFoto(@AuthenticationPrincipal UsuarioLogado logado, @RequestParam MultipartFile arquivo)
			throws IOException {
		Corretor corretor = corretores.findById(logado.corretorId()).orElseThrow();
		String nova = fotos.salvar(arquivo.getBytes()).arquivo();
		fotos.apagarSeDesfizer(nova);
		if (corretor.getFoto() != null) {
			fotos.apagarAposCommit(List.of(corretor.getFoto()));
		}
		corretor.setFoto(nova);
		return perfil(corretor);
	}

	private Perfil perfil(Corretor c) {
		return new Perfil(c.getNomeExibicao(), c.getCreci(), c.getWhatsapp(), c.getBio(),
				c.getFoto() == null ? null : "/midia/" + FotoArmazenamento.miniatura(c.getFoto()), c.getSlug(),
				props.urlDoSubdominio(c.getSlug()));
	}

}
