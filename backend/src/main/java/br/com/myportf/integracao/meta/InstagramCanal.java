package br.com.myportf.integracao.meta;

import br.com.myportf.config.AppProperties;
import br.com.myportf.foto.FotoArmazenamento;
import br.com.myportf.integracao.AguardarException;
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

/** O Instagram não permite editar um post pela API: edições viram um comentário no próprio post. */
@Component
class InstagramCanal implements CanalPublicacao {

	private static final int LIMITE_LEGENDA = 2200;

	/** Os containers expiram em 24 horas. */
	private static final Duration VALIDADE_ETAPA = Duration.ofHours(20);

	private static final Duration ESPERA = Duration.ofMinutes(1);

	private final MetaCliente meta;

	private final FotoArmazenamento fotos;

	private final AppProperties props;

	private final Clock relogio;

	InstagramCanal(MetaCliente meta, FotoArmazenamento fotos, AppProperties props, Clock relogio) {
		this.meta = meta;
		this.fotos = fotos;
		this.props = props;
		this.relogio = relogio;
	}

	@Override
	public Canal canal() {
		return Canal.INSTAGRAM;
	}

	@Override
	public String conta(Credenciais c) {
		return c.instagramId();
	}

	@Override
	public Post publicar(Contexto ctx) {
		Etapa etapa = ctx.etapa();
		if (etapa.publicando) {
			Optional<Post> existente = localizar(ctx);
			if (existente.isPresent()) {
				return existente.get();
			}
			if (situacao(ctx).equals("PUBLISHED")) {
				throw new AguardarException(ESPERA);
			}
			etapa.publicando = false;
		}
		Etapas.iniciar(ctx, relogio, VALIDADE_ETAPA);
		criarContainer(ctx);
		switch (situacao(ctx)) {
			case "FINISHED" -> {
			}
			case "IN_PROGRESS" -> throw new AguardarException(ESPERA);
			default -> {
				Etapas.reiniciar(ctx, relogio);
				throw MetaException.temporaria("O Instagram não conseguiu processar as fotos.");
			}
		}
		etapa.publicando = true;
		ctx.salvar();
		try {
			String id = meta
				.post(ctx.credenciais().instagramId() + "/media_publish", token(ctx), Map.of("creation_id", etapa.container))
				.path("id")
				.asString();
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
		List<String> mudancas = Textos.mudancas(anterior, ctx.conteudo());
		if (mudancas.isEmpty()) {
			return;
		}
		String texto = "Atualização do anúncio:\n- " + String.join("\n- ", mudancas) + "\nDetalhes: " + ctx.conteudo().url();
		Etapa etapa = ctx.etapa();
		// Uma tentativa anterior pode ter comentado sem que recebêssemos a resposta.
		if (etapa.publicando && jaComentou(ctx, idExterno, texto)) {
			return;
		}
		etapa.conteudo = ctx.conteudo();
		etapa.publicando = true;
		ctx.salvar();
		meta.post(idExterno + "/comments", token(ctx), Map.of("message", texto));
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
			.get(ctx.credenciais().instagramId() + "/media", token(ctx), Map.of("fields", "id,caption,permalink", "limit", "50"))
			.path("data");
		for (JsonNode m : recentes) {
			if (Textos.ehDoAnuncio(m.path("caption").asString(""), etapa.conteudo)) {
				return Optional.of(new Post(m.path("id").asString(), m.path("permalink").asString(""), etapa.conteudo));
			}
		}
		return Optional.empty();
	}

	private void criarContainer(Contexto ctx) {
		Etapa etapa = ctx.etapa();
		if (etapa.container != null) {
			return;
		}
		List<String> arquivos = etapa.conteudo.fotos().stream().limit(props.meta().instagramMaxFotos()).toList();
		String destino = ctx.credenciais().instagramId() + "/media";
		String legenda = Textos.legenda(etapa.conteudo, LIMITE_LEGENDA);
		Map<String, String> dados = new LinkedHashMap<>();
		if (arquivos.size() == 1) {
			dados.put("image_url", url(arquivos.getFirst()));
		}
		else {
			while (etapa.partes.size() < arquivos.size()) {
				String arquivo = arquivos.get(etapa.partes.size());
				etapa.partes.add(meta.post(destino, token(ctx), Map.of("image_url", url(arquivo), "is_carousel_item", "true"))
					.path("id")
					.asString());
				ctx.salvar();
			}
			dados.put("media_type", "CAROUSEL");
			dados.put("children", String.join(",", etapa.partes));
		}
		dados.put("caption", legenda);
		etapa.container = meta.post(destino, token(ctx), dados).path("id").asString();
		ctx.salvar();
	}

	private String situacao(Contexto ctx) {
		return meta.get(ctx.etapa().container, token(ctx), Map.of("fields", "status_code"))
			.path("status_code")
			.asString("ERROR");
	}

	/** O link é só uma conveniência: sem ele, o post continua publicado. */
	private String link(Contexto ctx, String id) {
		try {
			return meta.get(id, token(ctx), Map.of("fields", "permalink")).path("permalink").asString("");
		}
		catch (MetaException e) {
			return "";
		}
	}

	private boolean jaComentou(Contexto ctx, String id, String texto) {
		for (JsonNode c : meta.get(id + "/comments", token(ctx), Map.of("fields", "text", "limit", "50")).path("data")) {
			if (texto.equals(c.path("text").asString(""))) {
				return true;
			}
		}
		return false;
	}

	private String url(String arquivo) {
		return props.urlMidia(fotos.jpeg(arquivo));
	}

	private static String token(Contexto ctx) {
		return ctx.credenciais().tokenPagina();
	}

}
