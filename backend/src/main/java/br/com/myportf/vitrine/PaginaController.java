package br.com.myportf.vitrine;

import br.com.myportf.config.AppProperties;
import br.com.myportf.config.NaoEncontradoException;
import br.com.myportf.foto.FotoArmazenamento;
import br.com.myportf.integracao.Textos;
import br.com.myportf.tenant.Tenant;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.util.HtmlUtils;

/**
 * Entrega o HTML do frontend. Nas vitrines, acrescenta título, descrição e capa (Open Graph),
 * porque WhatsApp e redes sociais não executam JavaScript ao montar a prévia de um link.
 */
@Controller
class PaginaController {

	private static final int LIMITE_DESCRICAO = 200;

	private final VitrineService vitrines;

	private final FotoArmazenamento fotos;

	private final AppProperties props;

	/** Nulo em desenvolvimento, quando o frontend é servido pelo Vite. */
	private final String modelo;

	PaginaController(VitrineService vitrines, FotoArmazenamento fotos, AppProperties props) throws IOException {
		this.vitrines = vitrines;
		this.fotos = fotos;
		this.props = props;
		ClassPathResource index = new ClassPathResource("static/index.html");
		this.modelo = index.exists() ? index.getContentAsString(StandardCharsets.UTF_8) : null;
	}

	@GetMapping({ "/", "/entrar", "/convite/{token}", "/painel", "/painel/{*resto}", "/admin", "/admin/{*resto}" })
	ResponseEntity<String> pagina(HttpServletRequest request) {
		Tenant tenant = Tenant.de(request);
		if (tenant.tipo() != Tenant.Tipo.VITRINE) {
			return html(HttpStatus.OK, "MyPortf", null);
		}
		try {
			var v = vitrines.vitrine(tenant.slug());
			String descricao = v.bio() == null || v.bio().isBlank() ? "Imóveis de " + v.nome() : v.bio();
			return html(HttpStatus.OK, v.nome(), tags(v.nome(), descricao, props.urlDoSubdominio(tenant.slug()), null));
		}
		catch (NaoEncontradoException e) {
			return html(HttpStatus.NOT_FOUND, "Vitrine não encontrada", null);
		}
	}

	@GetMapping("/imovel/{id}")
	ResponseEntity<String> imovel(HttpServletRequest request, @PathVariable String id) {
		Tenant tenant = Tenant.de(request);
		try {
			if (tenant.tipo() != Tenant.Tipo.VITRINE || !id.matches("\\d{1,18}")) {
				throw new NaoEncontradoException("Imóvel não encontrado.");
			}
			var imovel = vitrines.imovel(tenant.slug(), Long.valueOf(id));
			var r = imovel.resumo();
			String preco = r.valor() == null ? "" : Textos.moeda(r.valor()) + " | ";
			String local = r.tipoRotulo() + " em " + r.bairro() + ", " + r.cidade() + "/" + r.uf() + ". ";
			String capa = imovel.fotos().isEmpty() ? null
					: props.urlMidia(fotos.jpeg(imovel.fotos().getFirst().url().substring("/midia/".length())));
			return html(HttpStatus.OK, r.titulo(), tags(r.titulo(),
					preco + local + imovel.descricao().replaceAll("\\s+", " "),
					props.urlDoSubdominio(tenant.slug()) + "/imovel/" + r.id(), capa));
		}
		catch (NaoEncontradoException e) {
			return html(HttpStatus.NOT_FOUND, "Imóvel não encontrado", null);
		}
	}

	/** O frontend mostra a própria página de erro. */
	ResponseEntity<String> naoEncontrada() {
		return html(HttpStatus.NOT_FOUND, "Página não encontrada", null);
	}

	private ResponseEntity<String> html(HttpStatus status, String titulo, String tags) {
		if (modelo == null) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND)
				.contentType(MediaType.TEXT_PLAIN)
				.body("Frontend não compilado. Em desenvolvimento, use o endereço do Vite: " + props.urlPainel());
		}
		String pagina = modelo.replace("<title>MyPortf</title>",
				"<title>" + escapar(titulo) + "</title>" + (tags == null ? "" : tags));
		return ResponseEntity.status(status)
			.contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8))
			.cacheControl(CacheControl.noCache())
			.body(pagina);
	}

	private static String tags(String titulo, String descricao, String url, String imagem) {
		String resumo = Textos.cortar(descricao, LIMITE_DESCRICAO);
		StringBuilder tags = new StringBuilder();
		tags.append("<meta name=\"description\" content=\"").append(escapar(resumo)).append("\">");
		propriedade(tags, "og:type", "website");
		propriedade(tags, "og:locale", "pt_BR");
		propriedade(tags, "og:title", titulo);
		propriedade(tags, "og:description", resumo);
		propriedade(tags, "og:url", url);
		if (imagem != null) {
			propriedade(tags, "og:image", imagem);
		}
		return tags.toString();
	}

	private static void propriedade(StringBuilder tags, String nome, String valor) {
		tags.append("<meta property=\"").append(nome).append("\" content=\"").append(escapar(valor)).append("\">");
	}

	private static String escapar(String texto) {
		return HtmlUtils.htmlEscape(texto, "UTF-8");
	}

}
