package br.com.myportf.integracao.meta;

import br.com.myportf.config.AppProperties;
import br.com.myportf.config.RegraException;
import br.com.myportf.cripto.CriptoService;
import br.com.myportf.integracao.Credenciais;
import br.com.myportf.integracao.meta.ConfiguracaoMetaService.App;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

/** Autorização do corretor (OAuth) e escolha da Página, do Instagram e do catálogo. */
@Service
public class ConexaoMetaService {

	record Pagina(String id, String nome, String instagramId, String instagramUsuario) {
	}

	record Catalogo(String id, String nome) {
	}

	record Opcoes(List<Pagina> paginas, List<Catalogo> catalogos) {
	}

	private final ConexaoMetaRepository conexoes;

	private final ConfiguracaoMetaService configuracao;

	private final CriptoService cripto;

	private final MetaCliente meta;

	private final AppProperties props;

	private final Clock relogio;

	ConexaoMetaService(ConexaoMetaRepository conexoes, ConfiguracaoMetaService configuracao, CriptoService cripto,
			MetaCliente meta, AppProperties props, Clock relogio) {
		this.conexoes = conexoes;
		this.configuracao = configuracao;
		this.cripto = cripto;
		this.meta = meta;
		this.props = props;
		this.relogio = relogio;
	}

	static String urlRetorno(AppProperties props) {
		return props.urlPainel() + "/api/painel/integracoes/meta/retorno";
	}

	boolean disponivel() {
		return configuracao.app().isPresent();
	}

	String urlAutorizacao(String state) {
		App app = app();
		Map<String, String> p = new TreeMap<>(
				Map.of("client_id", app.id(), "redirect_uri", urlRetorno(props), "state", state, "response_type", "code"));
		if (app.configId() != null) {
			p.put("config_id", app.configId());
		}
		else {
			p.put("scope", props.meta().escopos());
		}
		StringBuilder url = new StringBuilder(
				props.meta().dialogUrl() + "/" + props.meta().versao() + "/dialog/oauth");
		String separador = "?";
		for (var e : p.entrySet()) {
			url.append(separador).append(e.getKey()).append('=').append(URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8));
			separador = "&";
		}
		return url.toString();
	}

	/** Troca o código por um token de longa duração. As contas escolhidas antes são mantidas. */
	void concluirAutorizacao(Long corretorId, String codigo) {
		App app = app();
		String curto = meta
			.get("oauth/access_token", null,
					Map.of("client_id", app.id(), "client_secret", app.secret(), "redirect_uri", urlRetorno(props), "code", codigo))
			.path("access_token")
			.asString();
		JsonNode longo = meta.get("oauth/access_token", null, Map.of("grant_type", "fb_exchange_token", "client_id", app.id(),
				"client_secret", app.secret(), "fb_exchange_token", curto));
		String token = longo.path("access_token").asString();
		long segundos = longo.path("expires_in").asLong(0);
		Instant agora = relogio.instant();

		ConexaoMeta c = conexoes.findById(corretorId).orElseGet(ConexaoMeta::new);
		c.setCorretorId(corretorId);
		c.setTokenUsuarioCifrado(cripto.cifrar(token, contexto(corretorId, "token_usuario")));
		c.setTokenExpiraEm(segundos > 0 ? agora.plusSeconds(segundos) : null);
		c.setConectadoEm(agora);
		c.setReconectar(false);
		if (c.getPaginaId() != null) {
			atualizarPagina(c, token);
		}
		conexoes.save(c);
	}

	Opcoes opcoes(Long corretorId) {
		String token = tokenUsuario(exigir(corretorId));
		List<Pagina> paginas = new ArrayList<>();
		for (JsonNode p : paginas(token)) {
			JsonNode ig = p.path("instagram_business_account");
			paginas.add(new Pagina(p.path("id").asString(), p.path("name").asString(""), ig.path("id").asString(null),
					ig.path("username").asString(null)));
		}
		return new Opcoes(paginas, catalogos(token));
	}

	/** Só aceita contas que a própria Meta lista para este corretor. */
	void selecionar(Long corretorId, String paginaId, String catalogoId) {
		ConexaoMeta c = exigir(corretorId);
		String token = tokenUsuario(c);
		c.setPaginaId(paginaId);
		if (!atualizarPagina(c, token)) {
			throw new RegraException("paginaId", "Página não encontrada na sua conta.");
		}
		if (catalogoId == null || catalogoId.isBlank()) {
			c.setCatalogoId(null);
			c.setCatalogoNome(null);
		}
		else {
			Catalogo catalogo = catalogos(token).stream()
				.filter(k -> k.id().equals(catalogoId))
				.findFirst()
				.orElseThrow(() -> new RegraException("catalogoId", "Catálogo não encontrado na sua conta."));
			c.setCatalogoId(catalogo.id());
			c.setCatalogoNome(catalogo.nome());
		}
		conexoes.save(c);
	}

	@Transactional
	public void desconectar(Long corretorId) {
		conexoes.deleteById(corretorId);
	}

	@Transactional
	public void marcarParaReconectar(Long corretorId) {
		conexoes.findById(corretorId).ifPresent(c -> c.setReconectar(true));
	}

	/** Nulo se o corretor não conectou a conta. */
	@Transactional(readOnly = true)
	public Credenciais credenciais(Long corretorId) {
		return conexoes.findById(corretorId)
			.map(c -> new Credenciais(tokenUsuario(c),
					c.getTokenPaginaCifrado() == null ? null
							: cripto.decifrar(c.getTokenPaginaCifrado(), contexto(corretorId, "token_pagina")),
					c.getPaginaId(), c.getInstagramId(), c.getCatalogoId()))
			.orElse(null);
	}

	private boolean atualizarPagina(ConexaoMeta c, String token) {
		for (JsonNode p : paginas(token)) {
			if (p.path("id").asString("").equals(c.getPaginaId())) {
				JsonNode ig = p.path("instagram_business_account");
				c.setPaginaNome(p.path("name").asString(""));
				c.setInstagramId(ig.path("id").asString(null));
				c.setInstagramUsuario(ig.path("username").asString(null));
				c.setTokenPaginaCifrado(
						cripto.cifrar(p.path("access_token").asString(), contexto(c.getCorretorId(), "token_pagina")));
				return true;
			}
		}
		return false;
	}

	private List<JsonNode> paginas(String token) {
		return itens(meta.get("me/accounts", token,
				Map.of("fields", "id,name,access_token,instagram_business_account{id,username}", "limit", "100")));
	}

	private List<Catalogo> catalogos(String token) {
		Map<String, Catalogo> porId = new TreeMap<>();
		for (JsonNode empresa : itens(meta.get("me/businesses", token,
				Map.of("fields", "owned_product_catalogs{id,name},client_product_catalogs{id,name}", "limit", "100")))) {
			for (String origem : List.of("owned_product_catalogs", "client_product_catalogs")) {
				for (JsonNode k : itens(empresa.path(origem))) {
					porId.put(k.path("id").asString(), new Catalogo(k.path("id").asString(), k.path("name").asString("")));
				}
			}
		}
		return List.copyOf(porId.values());
	}

	private static List<JsonNode> itens(JsonNode resposta) {
		List<JsonNode> lista = new ArrayList<>();
		resposta.path("data").forEach(lista::add);
		return lista;
	}

	private App app() {
		return configuracao.app()
			.orElseThrow(() -> new RegraException("O administrador ainda não configurou a integração com a Meta."));
	}

	private ConexaoMeta exigir(Long corretorId) {
		return conexoes.findById(corretorId).orElseThrow(() -> new RegraException("Conecte sua conta da Meta primeiro."));
	}

	private String tokenUsuario(ConexaoMeta c) {
		return cripto.decifrar(c.getTokenUsuarioCifrado(), contexto(c.getCorretorId(), "token_usuario"));
	}

	private static String contexto(Long corretorId, String campo) {
		return "conexao_meta:" + corretorId + ":" + campo;
	}

}
