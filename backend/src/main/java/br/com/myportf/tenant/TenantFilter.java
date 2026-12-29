package br.com.myportf.tenant;

import br.com.myportf.config.AppProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 100)
public class TenantFilter extends OncePerRequestFilter {

	private final AppProperties props;

	public TenantFilter(AppProperties props) {
		this.props = props;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		Tenant tenant = Tenant.doHost(request.getServerName(), props.baseDomain(), AppProperties.SUBDOMINIO_PAINEL);
		tenant.guardarEm(request);
		String caminho = request.getRequestURI();
		boolean soPainel = caminho.startsWith("/api/auth") || caminho.startsWith("/api/admin")
				|| caminho.startsWith("/api/painel");
		boolean soVitrine = caminho.startsWith("/api/vitrine");
		if (soPainel && tenant.tipo() != Tenant.Tipo.PAINEL || soVitrine && tenant.tipo() != Tenant.Tipo.VITRINE) {
			response.sendError(HttpServletResponse.SC_NOT_FOUND);
			return;
		}
		chain.doFilter(request, response);
	}

	/** O despacho de erro reaproveita o atributo já definido. */
	@Override
	protected boolean shouldNotFilterErrorDispatch() {
		return true;
	}

}
