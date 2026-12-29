package br.com.myportf.integracao.meta;

import br.com.myportf.config.AppProperties;
import br.com.myportf.foto.FotoArmazenamento;
import br.com.myportf.integracao.Canal;
import br.com.myportf.integracao.CanalPublicacao;
import br.com.myportf.integracao.Conteudo;
import br.com.myportf.integracao.Credenciais;
import br.com.myportf.integracao.Etapa;
import br.com.myportf.integracao.Textos;
import java.time.Clock;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/** Post na Página com várias fotos. Edições atualizam só o texto; as fotos novas ficam no link. */
@Component
class FacebookCanal implements CanalPublicacao {

	private static final int LIMITE_TEXTO = 10_000;

	/** Fotos enviadas e não publicadas são apagadas pelo Facebook em cerca de 24 horas. */
	private static final Duration VALIDADE_ETAPA = Duration.ofHours(20);

	private final MetaCliente meta;

	private final FotoArmazenamento fotos;

	private final AppProperties props;

	private final Clock relogio;

	FacebookCanal(MetaCliente meta, FotoArmazenamento fotos, AppProperties props, Clock relogio) {
		this.meta = meta;
		this.fotos = fotos;
		this.props = props;
		this.relogio = relogio;
	}

	@Override
	public Canal canal() {
		return Canal.FACEBOOK;
	}

	@Override
	public String conta(Credenciais c) {
		return c.paginaId();
	}

	@Override
	public Post publicar(Contexto ctx) {
		Etapa etapa = ctx.etapa();
		if (etapa.publicando) {
			Optional<Post> existente = localizar(ctx);
			if (existente.isPresent()) {
				return existente.get();
			}
			etapa.publicando = false;
		}
		Etapas.iniciar(ctx, relogio, VALIDADE_ETAPA);
		String pagina = ctx.credenciais().paginaId();
		List<String> arquivos = etapa.conteudo.fotos().stream().limit(props.meta().facebookMaxFotos()).toList();
		while (etapa.partes.size() < arquivos.size()) {
			String url = props.urlMidia(fotos.jpeg(arquivos.get(etapa.partes.size())));
			etapa.partes
				.add(meta.post(pagina + "/photos", token(ctx), Map.of("url", url, "published", "false")).path("id").asString());
			ctx.salvar();
		}
		Map<String, String> dados = new LinkedHashMap<>();
		dados.put("message", Textos.legenda(etapa.conteudo, LIMITE_TEXTO));
		for (int i = 0; i < etapa.partes.size(); i++) {
			dados.put("attached_media[" + i + "]", "{\"media_fbid\":\"" + etapa.partes.get(i) + "\"}");
		}
		etapa.publicando = true;
		ctx.salvar();
		try {
			String id = meta.post(pagina + "/feed", token(ctx), dados).path("id").asString();
			return new Post(id, link(ctx, id), etapa.conteudo);
		}
		catch (MetaException e) {
			if (!e.incerta()) {
				etapa.publicando = false;
				ctx.salvar();
			}
			throw e;
		}
	}

	@Override
	public void atualizar(Contexto ctx, String idExterno, Conteudo anterior) {
		String texto = Textos.legenda(ctx.conteudo(), LIMITE_TEXTO);
		if (!texto.equals(Textos.legenda(anterior, LIMITE_TEXTO))) {
			meta.post(idExterno, token(ctx), Map.of("message", texto));
		}
	}

	@Override
	public void remover(Contexto ctx, String idExterno) {
		meta.delete(idExterno, token(ctx));
	}

	@Override
	public Optional<Post> localizar(Contexto ctx) {
		Etapa etapa = ctx.etapa();
		if (!etapa.publicando) {
			return Optional.empty();
		}
		JsonNode recentes = meta
			.get(ctx.credenciais().paginaId() + "/feed", token(ctx), Map.of("fields", "id,message,permalink_url", "limit", "50"))
			.path("data");
		for (JsonNode p : recentes) {
			if (Textos.ehDoAnuncio(p.path("message").asString(""), etapa.conteudo)) {
				return Optional.of(new Post(p.path("id").asString(), p.path("permalink_url").asString(""), etapa.conteudo));
			}
		}
		return Optional.empty();
	}

	/** O link é só uma conveniência: sem ele, o post continua publicado. */
	private String link(Contexto ctx, String id) {
		try {
			return meta.get(id, token(ctx), Map.of("fields", "permalink_url")).path("permalink_url").asString("");
		}
		catch (MetaException e) {
			return "";
		}
	}

	private static String token(Contexto ctx) {
		return ctx.credenciais().tokenPagina();
	}

}
