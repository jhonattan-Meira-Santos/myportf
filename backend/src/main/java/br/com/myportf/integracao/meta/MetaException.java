package br.com.myportf.integracao.meta;

import java.util.Set;

public class MetaException extends RuntimeException {

	public enum Tipo {
		/** Token expirado, revogado ou sem permissão. */
		AUTORIZACAO,
		/** Limite de uso, instabilidade ou falha de conexão. */
		TEMPORARIO,
		/** A Meta recusou o pedido: repetir sem alterar nada não resolve. */
		CONTEUDO
	}

	/** 1 e 2: instabilidade; 9007: mídia ainda em processamento; demais: limites de uso. */
	private static final Set<Integer> CODIGOS_TEMPORARIOS = Set.of(1, 2, 4, 9, 17, 32, 341, 613, 9007, 80002, 80009,
			80014);

	private static final int OBJETO_INEXISTENTE = 33;

	private final Tipo tipo;

	private final boolean incerta;

	private final boolean inexistente;

	private MetaException(String mensagem, Tipo tipo, boolean incerta, boolean inexistente) {
		super(mensagem);
		this.tipo = tipo;
		this.incerta = incerta;
		this.inexistente = inexistente;
	}

	static MetaException daResposta(int http, int codigo, int subcodigo, boolean transitorio, String mensagem) {
		if (codigo == 190 || codigo == 102) {
			return new MetaException("A autorização da Meta expirou ou foi revogada. Reconecte sua conta.",
					Tipo.AUTORIZACAO, false, false);
		}
		if (codigo == 10 || codigo >= 200 && codigo < 300) {
			return new MetaException("Sem permissão na Meta. Reconecte aceitando todas as permissões. (" + mensagem + ")",
					Tipo.AUTORIZACAO, false, false);
		}
		boolean temporario = transitorio || http >= 500 || http == 429 || CODIGOS_TEMPORARIOS.contains(codigo);
		boolean incerta = http >= 500 || codigo == 1 || codigo == 2;
		return new MetaException("A Meta respondeu: " + mensagem, temporario ? Tipo.TEMPORARIO : Tipo.CONTEUDO, incerta,
				codigo == 100 && subcodigo == OBJETO_INEXISTENTE);
	}

	static MetaException semResposta() {
		return new MetaException("Não foi possível falar com a Meta.", Tipo.TEMPORARIO, true, false);
	}

	public static MetaException temporaria(String mensagem) {
		return new MetaException(mensagem, Tipo.TEMPORARIO, true, false);
	}

	public static MetaException conteudo(String mensagem) {
		return new MetaException(mensagem, Tipo.CONTEUDO, false, false);
	}

	public Tipo tipo() {
		return tipo;
	}

	/** O pedido pode ter sido executado mesmo com o erro. */
	public boolean incerta() {
		return incerta;
	}

	public boolean inexistente() {
		return inexistente;
	}

}
