package br.com.myportf.anuncio;

public enum Finalidade {

	VENDA("Venda", "VENDIDO"), ALUGUEL("Aluguel", "ALUGADO");

	private final String rotulo;

	private final String encerrado;

	Finalidade(String rotulo, String encerrado) {
		this.rotulo = rotulo;
		this.encerrado = encerrado;
	}

	public String rotulo() {
		return rotulo;
	}

	/** Como descrever o imóvel quando deixa de estar disponível. */
	public String encerrado() {
		return encerrado;
	}

}
