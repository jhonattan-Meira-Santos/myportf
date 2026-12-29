package br.com.myportf.integracao;

import java.time.Duration;

/** A rede ainda está processando: retomar depois, sem contar como falha. */
public class AguardarException extends RuntimeException {

	private final Duration espera;

	public AguardarException(Duration espera) {
		super("Aguardando processamento da rede", null, false, false);
		this.espera = espera;
	}

	public Duration espera() {
		return espera;
	}

}
