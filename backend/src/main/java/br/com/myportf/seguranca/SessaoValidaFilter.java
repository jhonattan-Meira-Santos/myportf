package br.com.myportf.seguranca;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/** Derruba a sessão de quem foi suspenso ou trocou a senha depois de entrar. */
class SessaoValidaFilter extends OncePerRequestFilter {

	private final UsuarioRepository usuarios;

	SessaoValidaFilter(UsuarioRepository usuarios) {
		this.usuarios = usuarios;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		if (auth != null && auth.getPrincipal() instanceof UsuarioLogado logado) {
			boolean valida = usuarios.findById(logado.id())
				.filter(u -> u.isAtivo() && u.getVersaoSenha() == logado.versaoSenha())
				.isPresent();
			if (!valida) {
				SecurityContextHolder.clearContext();
				var sessao = request.getSession(false);
				if (sessao != null) {
					sessao.invalidate();
				}
			}
		}
		chain.doFilter(request, response);
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return !request.getRequestURI().startsWith("/api/");
	}

}
