package br.com.myportf.integracao;

/** Tokens decifrados; existem só em memória, durante a sincronização. */
public record Credenciais(String tokenUsuario, String tokenPagina, String paginaId, String instagramId,
		String catalogoId) {

	@Override
	public String toString() {
		return "Credenciais[ocultas]";
	}

}
