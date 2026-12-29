package br.com.myportf.vitrine;

import br.com.myportf.anuncio.AnuncioDtos.Pagina;
import br.com.myportf.anuncio.AnuncioDtos.Resumo;
import br.com.myportf.tenant.Tenant;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/vitrine")
class VitrineController {

	private final VitrineService servico;

	VitrineController(VitrineService servico) {
		this.servico = servico;
	}

	@GetMapping
	VitrineService.Vitrine vitrine(HttpServletRequest request) {
		return servico.vitrine(Tenant.de(request).slug());
	}

	@GetMapping("/imoveis")
	Pagina<Resumo> buscar(HttpServletRequest request, VitrineService.Filtro filtro) {
		return servico.buscar(Tenant.de(request).slug(), filtro);
	}

	@GetMapping("/imoveis/{id}")
	VitrineService.Imovel imovel(HttpServletRequest request, @PathVariable Long id) {
		return servico.imovel(Tenant.de(request).slug(), id);
	}

}
