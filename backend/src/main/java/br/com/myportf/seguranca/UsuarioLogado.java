package br.com.myportf.seguranca;

import java.io.Serializable;
import java.security.Principal;

/** Guardado na sessão. corretorId é nulo para administradores. */
public record UsuarioLogado(Long id, String nome, Papel papel, Long corretorId, int versaoSenha)
		implements Principal, Serializable {

	@Override
	public String getName() {
		return String.valueOf(id);
	}

}
