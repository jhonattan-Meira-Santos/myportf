package br.com.myportf.integracao;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Progresso de uma operação feita em várias chamadas, salvo entre elas para poder ser retomado. */
public class Etapa {

	/** Conteúdo com que a operação começou. */
	public Conteudo conteudo;

	public Instant iniciadaEm;

	/** Fotos já enviadas à rede. */
	public List<String> partes = new ArrayList<>();

	public String container;

	/** A chamada que cria o post foi feita e não sabemos ainda se deu certo. */
	public boolean publicando;

	/** Protocolo de um lote processado pela rede em segundo plano. */
	public String protocolo;

	public int esperas;

}
