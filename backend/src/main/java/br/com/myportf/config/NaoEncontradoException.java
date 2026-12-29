package br.com.myportf.config;

/** Também usada quando o recurso existe mas é de outro corretor, para não revelar a existência. */
public class NaoEncontradoException extends RuntimeException {

	public NaoEncontradoException(String mensagem) {
		super(mensagem);
	}

}
