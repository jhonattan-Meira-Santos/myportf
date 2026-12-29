package br.com.myportf.seguranca;

import br.com.myportf.config.AppProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;

@Configuration
class SegurancaConfig {

	@Bean
	SecurityFilterChain filtros(HttpSecurity http, UsuarioRepository usuarios, SecurityContextRepository contextos,
			AppProperties props) throws Exception {
		CookieCsrfTokenRepository csrf = CookieCsrfTokenRepository.withHttpOnlyFalse();
		csrf.setCookieCustomizer(c -> c.secure(props.cookieSeguro()).sameSite("Lax"));
		return http
			.authorizeHttpRequests(a -> a.requestMatchers("/api/admin/**")
				.hasRole(Papel.ADMIN.name())
				.requestMatchers("/api/painel/**")
				.hasRole(Papel.CORRETOR.name())
				.requestMatchers("/api/auth/senha")
				.authenticated()
				.anyRequest()
				.permitAll())
			.csrf(c -> c.spa().csrfTokenRepository(csrf))
			.securityContext(s -> s.securityContextRepository(contextos))
			.addFilterBefore(new SessaoValidaFilter(usuarios), AuthorizationFilter.class)
			.exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
			.headers(h -> h.referrerPolicy(r -> r.policy(
					org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy.SAME_ORIGIN)))
			.formLogin(f -> f.disable())
			.httpBasic(b -> b.disable())
			.logout(l -> l.disable())
			.requestCache(r -> r.disable())
			.build();
	}

	@Bean
	SecurityContextRepository contextos() {
		return new HttpSessionSecurityContextRepository();
	}

	@Bean
	PasswordEncoder encoder() {
		return new BCryptPasswordEncoder();
	}

}
