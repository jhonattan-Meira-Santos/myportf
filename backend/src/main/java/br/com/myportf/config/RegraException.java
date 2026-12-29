package br.com.myportf.config;

/** Regra de negócio violada: a mensagem é exibida ao usuário. */
public class RegraException extends RuntimeException {

	private final String campo;

	public RegraException(String mensagem) {
		this(null, mensagem);
	}

	public RegraException(String campo, String mensagem) {
		super(mensagem);
		this.campo = campo;
	}

	public String campo() {
		return campo;
	}

}
