package br.com.myportf.integracao;

public enum Situacao {

	/** Vinculado, mas o anúncio ainda é rascunho. */
	AGUARDANDO,
	/** Há uma publicação, edição ou remoção na fila. */
	PENDENTE, PUBLICADO, ERRO,
	/** A autorização da Meta falta, expirou ou foi revogada. */
	RECONECTAR, DESVINCULADO

}
