package br.com.myportf.tenant;

import br.com.myportf.config.AppProperties;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ContextoController {

	record Contexto(Tenant.Tipo tipo, String slug, String urlPainel, String modeloUrlVitrine, int maxFotos) {
	}

	private final AppProperties props;

	ContextoController(AppProperties props) {
		this.props = props;
	}

	@GetMapping("/api/contexto")
	Contexto contexto(HttpServletRequest request) {
		Tenant tenant = Tenant.de(request);
		return new Contexto(tenant.tipo(), tenant.slug(), props.urlPainel(), props.urlDoSubdominio("{slug}"),
				props.fotos().maximoPorAnuncio());
	}

}
