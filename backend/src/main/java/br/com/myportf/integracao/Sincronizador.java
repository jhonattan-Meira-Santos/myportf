package br.com.myportf.integracao;

import br.com.myportf.config.AppProperties;
import br.com.myportf.integracao.CanalPublicacao.Contexto;
import br.com.myportf.integracao.CanalPublicacao.Post;
import br.com.myportf.integracao.FilaService.Trabalho;
import br.com.myportf.integracao.meta.MetaException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Compara o que o anúncio é hoje com o que está publicado em cada rede e corrige a diferença. */
@Component
public class Sincronizador {

	private static final Logger log = LoggerFactory.getLogger(Sincronizador.class);

	private static final int SIMULTANEOS = 5;

	private final FilaService fila;

	private final Map<Canal, CanalPublicacao> canais;

	private final AppProperties props;

	Sincronizador(FilaService fila, List<CanalPublicacao> canais, AppProperties props) {
		this.fila = fila;
		this.canais = canais.stream().collect(Collectors.toMap(CanalPublicacao::canal, Function.identity()));
		this.props = props;
	}

	@Scheduled(fixedDelayString = "${app.sync.intervalo}")
	void ciclo() {
		if (props.sync().ativo()) {
			executarPendentes();
		}
	}

	/** Devolve quantas publicações foram processadas. */
	public int executarPendentes() {
		List<Long> ids = fila.reivindicar(SIMULTANEOS);
		try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
			ids.forEach(id -> executor.submit(() -> sincronizar(id)));
		}
		return ids.size();
	}

	private void sincronizar(Long id) {
		Trabalho t = null;
		try {
			t = fila.carregar(id);
			conciliar(t);
		}
		catch (AguardarException e) {
			fila.aguardar(t, t.etapa(), e.espera());
		}
		catch (MetaException e) {
			log.warn("Falha ao sincronizar publicação {} ({}): {}", id, t.canal(), e.getMessage());
			fila.falhou(t, e);
		}
		catch (RuntimeException e) {
			log.error("Erro inesperado ao sincronizar publicação {}", id, e);
			if (t != null) {
				fila.falhou(t, MetaException.temporaria("Erro interno ao sincronizar. Vamos tentar de novo."));
			}
		}
	}

	private void conciliar(Trabalho t) {
		CanalPublicacao canal = canais.get(t.canal());
		boolean nadaPublicado = t.idExterno() == null && t.etapa().conteudo == null;
		if (t.desejado() == null && nadaPublicado) {
			fila.removido(t);
			return;
		}
		String conta = t.credenciais() == null ? null : canal.conta(t.credenciais());
		if (conta == null) {
			fila.parar(t, Situacao.RECONECTAR, "Conecte sua conta em Integrações para continuar.");
			return;
		}
		if (!nadaPublicado && t.contaId() != null && !t.contaId().equals(conta)) {
			fila.parar(t, Situacao.ERRO,
					"Este post está em outra conta. Selecione a conta original em Integrações ou apague-o direto na rede.");
			return;
		}
		Contexto contexto = new Contexto(t.id(), t.desejado(), t.credenciais(), t.etapa(),
				etapa -> fila.salvarEtapa(t.id(), conta, etapa));
		if (t.desejado() == null) {
			remover(t, canal, contexto);
		}
		else if (t.idExterno() == null) {
			fila.publicado(t, conta, canal.publicar(contexto));
		}
		else {
			atualizar(t, canal, contexto, conta);
		}
	}

	private void remover(Trabalho t, CanalPublicacao canal, Contexto contexto) {
		String id = t.idExterno() != null ? t.idExterno() : canal.localizar(contexto).map(Post::id).orElse(null);
		if (id != null) {
			try {
				canal.remover(contexto, id);
			}
			catch (MetaException e) {
				if (!e.inexistente()) {
					throw e;
				}
			}
		}
		fila.removido(t);
	}

	private void atualizar(Trabalho t, CanalPublicacao canal, Contexto contexto, String conta) {
		try {
			if (!t.desejado().equals(t.publicado())) {
				canal.atualizar(contexto, t.idExterno(), t.publicado());
			}
			fila.publicado(t, conta, new Post(t.idExterno(), null, t.desejado()));
		}
		catch (MetaException e) {
			if (!e.inexistente()) {
				throw e;
			}
			fila.postSumiu(t);
		}
	}

}
