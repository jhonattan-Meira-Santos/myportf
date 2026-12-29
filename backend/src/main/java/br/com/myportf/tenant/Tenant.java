package br.com.myportf.tenant;

import jakarta.servlet.http.HttpServletRequest;

/** De qual endereço a requisição veio. O slug só existe em vitrines. */
public record Tenant(Tipo tipo, String slug) {

	public enum Tipo {
		PAINEL, VITRINE, RAIZ
	}

	private static final String ATRIBUTO = Tenant.class.getName();

	public static Tenant de(HttpServletRequest request) {
		return (Tenant) request.getAttribute(ATRIBUTO);
	}

	void guardarEm(HttpServletRequest request) {
		request.setAttribute(ATRIBUTO, this);
	}

	static Tenant doHost(String host, String baseDomain, String subdominioPainel) {
		String nome = host.toLowerCase();
		String sufixo = "." + baseDomain.toLowerCase();
		if (!nome.endsWith(sufixo)) {
			return new Tenant(Tipo.RAIZ, null);
		}
		String subdominio = nome.substring(0, nome.length() - sufixo.length());
		if (subdominio.equals(subdominioPainel)) {
			return new Tenant(Tipo.PAINEL, null);
		}
		if (subdominio.equals("www")) {
			return new Tenant(Tipo.RAIZ, null);
		}
		return new Tenant(Tipo.VITRINE, subdominio);
	}

}
