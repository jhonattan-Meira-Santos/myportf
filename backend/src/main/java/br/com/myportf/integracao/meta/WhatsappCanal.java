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
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Item no catálogo da Meta ligado ao WhatsApp. O identificador é nosso, então repetir o envio
 * atualiza o mesmo item em vez de criar outro. O lote é processado em segundo plano pela Meta.
 */
@Component
class WhatsappCanal implements CanalPublicacao {

	private static final int LIMITE_TITULO = 100;

	private static final int LIMITE_DESCRICAO = 5000;

	private static final Duration VALIDADE_ETAPA = Duration.ofHours(20);

	private static final Duration ESPERA = Duration.ofSeconds(30);

	private final MetaCliente meta;

	private final FotoArmazenamento fotos;

	private final AppProperties props;

	private final JsonMapper json;

	private final Clock relogio;

	WhatsappCanal(MetaCliente meta, FotoArmazenamento fotos, AppProperties props, JsonMapper json, Clock relogio) {
		this.meta = meta;
		this.fotos = fotos;
		this.props = props;
		this.json = json;
		this.relogio = relogio;
	}

	@Override
	public Canal canal() {
		return Canal.WHATSAPP;
	}

	@Override
	public String conta(Credenciais c) {
		return c.catalogoId();
	}

	@Override
	public Post publicar(Contexto ctx) {
		enviar(ctx);
		return new Post(idDoItem(ctx), "", ctx.conteudo());
	}

	@Override
	public void atualizar(Contexto ctx, String idExterno, Conteudo anterior) {
		enviar(ctx);
	}

	@Override
	public void remover(Contexto ctx, String idExterno) {
		lote(ctx, "DELETE", Map.of("id", idExterno));
	}

	@Override
	public Optional<Post> localizar(Contexto ctx) {
		return Optional.of(new Post(idDoItem(ctx), "", ctx.etapa().conteudo));
	}

	private void enviar(Contexto ctx) {
		Etapa etapa = ctx.etapa();
		Etapas.iniciar(ctx, relogio, VALIDADE_ETAPA);
		if (etapa.protocolo == null) {
			etapa.protocolo = lote(ctx, "UPDATE", item(ctx));
			ctx.salvar();
		}
		JsonNode situacao = meta
			.get(ctx.credenciais().catalogoId() + "/check_batch_request_status", token(ctx),
					Map.of("handle", etapa.protocolo, "load_ids_of_invalid_requests", "true"))
			.path("data")
			.path(0);
		if (!situacao.path("status").asString("").equalsIgnoreCase("finished")) {
			throw new AguardarException(ESPERA);
		}
		if (situacao.path("errors_total_count").asInt(0) > 0) {
			Etapas.reiniciar(ctx, relogio);
			String motivo = situacao.path("errors").path(0).path("message").asString("item recusado");
			throw MetaException.conteudo("O catálogo recusou o anúncio: " + motivo);
		}
	}

	/** Devolve o protocolo do lote. */
	private String lote(Contexto ctx, String metodo, Map<String, Object> item) {
		String pedidos = json.writeValueAsString(List.of(Map.of("method", metodo, "data", item)));
		JsonNode resposta = meta.post(ctx.credenciais().catalogoId() + "/items_batch", token(ctx),
				Map.of("item_type", "PRODUCT_ITEM", "allow_upsert", "true", "requests", pedidos));
		JsonNode erro = resposta.path("validation_status").path(0).path("errors").path(0);
		if (erro.isObject()) {
			throw MetaException.conteudo("O catálogo recusou o anúncio: " + erro.path("message").asString("item inválido"));
		}
		return resposta.path("handles").path(0).asString();
	}

	private Map<String, Object> item(Contexto ctx) {
		Conteudo c = ctx.conteudo();
		if (c.valor() == null) {
			throw MetaException.conteudo("O catálogo do WhatsApp exige um valor no anúncio.");
		}
		Map<String, Object> item = new LinkedHashMap<>();
		item.put("id", idDoItem(ctx));
		item.put("title", Textos.cortar(c.titulo(), LIMITE_TITULO));
		item.put("description", Textos.legenda(c, LIMITE_DESCRICAO));
		item.put("availability", c.disponivel() ? "in stock" : "out of stock");
		item.put("condition", "used");
		item.put("brand", c.tipoImovel().rotulo());
		item.put("price", c.valor().setScale(2, RoundingMode.HALF_UP).toPlainString() + " BRL");
		item.put("link", c.url());
		item.put("image", c.fotos()
			.stream()
			.limit(props.meta().whatsappMaxFotos())
			.map(f -> Map.of("url", props.urlMidia(fotos.jpeg(f))))
			.toList());
		return item;
	}

	private static String idDoItem(Contexto ctx) {
		return "myportf-" + ctx.publicacaoId();
	}

	private static String token(Contexto ctx) {
		return ctx.credenciais().tokenUsuario();
	}

}
