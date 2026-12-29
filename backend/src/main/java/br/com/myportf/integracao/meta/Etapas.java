package br.com.myportf.integracao.meta;

import br.com.myportf.integracao.CanalPublicacao.Contexto;
import br.com.myportf.integracao.Etapa;
import java.time.Clock;
import java.time.Duration;

final class Etapas {

	private Etapas() {
	}

	/** Continua de onde parou, a menos que o anúncio tenha mudado ou o que já foi enviado tenha vencido. */
	static void iniciar(Contexto ctx, Clock relogio, Duration validade) {
		Etapa etapa = ctx.etapa();
		boolean aproveitavel = ctx.conteudo().equals(etapa.conteudo)
				&& etapa.iniciadaEm.plus(validade).isAfter(relogio.instant());
		if (!aproveitavel) {
			reiniciar(ctx, relogio);
		}
	}

	static void reiniciar(Contexto ctx, Clock relogio) {
		Etapa etapa = ctx.etapa();
		etapa.conteudo = ctx.conteudo();
		etapa.iniciadaEm = relogio.instant();
		etapa.partes.clear();
		etapa.container = null;
		etapa.protocolo = null;
		etapa.publicando = false;
		etapa.esperas = 0;
		ctx.salvar();
	}

}
