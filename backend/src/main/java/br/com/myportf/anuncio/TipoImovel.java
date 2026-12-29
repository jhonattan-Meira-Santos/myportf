package br.com.myportf.anuncio;

public enum TipoImovel {

	CASA("Casa"), CASA_CONDOMINIO("Casa em condomínio"), APARTAMENTO("Apartamento"), COBERTURA("Cobertura"),
	STUDIO("Studio"), KITNET("Kitnet"), LOFT("Loft"), SOBRADO("Sobrado"), TERRENO("Terreno"), CHACARA("Chácara"),
	FAZENDA("Fazenda"), SALA_COMERCIAL("Sala comercial"), LOJA("Loja"), GALPAO("Galpão"), PREDIO("Prédio");

	private final String rotulo;

	TipoImovel(String rotulo) {
		this.rotulo = rotulo;
	}

	public String rotulo() {
		return rotulo;
	}

}
