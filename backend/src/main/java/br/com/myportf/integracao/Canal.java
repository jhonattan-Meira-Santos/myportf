package br.com.myportf.integracao;

public enum Canal {

	INSTAGRAM("Instagram"), FACEBOOK("Página do Facebook"), WHATSAPP("Catálogo do WhatsApp");

	private final String rotulo;

	Canal(String rotulo) {
		this.rotulo = rotulo;
	}

	public String rotulo() {
		return rotulo;
	}

}
