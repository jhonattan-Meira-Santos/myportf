package br.com.myportf.integracao;

import java.util.Optional;
import java.util.function.Consumer;

public interface CanalPublicacao {

	/** Conteudo é nulo quando o anúncio não existe mais. Alterações na etapa só persistem com salvar(). */
	record Contexto(Long publicacaoId, Conteudo conteudo, Credenciais credenciais, Etapa etapa,
			Consumer<Etapa> gravador) {

		public void salvar() {
			gravador.accept(etapa);
		}

	}

	/** conteudo: o que foi de fato publicado, que pode ser anterior à última edição. */
	record Post(String id, String link, Conteudo conteudo) {
	}

	Canal canal();

	/** Identificador da conta de destino, ou nulo se o corretor não a configurou. */
	String conta(Credenciais credenciais);

	Post publicar(Contexto contexto);

	void atualizar(Contexto contexto, String idExterno, Conteudo anterior);

	void remover(Contexto contexto, String idExterno);

	/** Procura um post cuja criação terminou sem resposta. */
	Optional<Post> localizar(Contexto contexto);

}
