package br.com.myportf.integracao;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.deleteRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.myportf.IntegracaoBase;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.http.Fault;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;

/** A Meta é simulada: estes testes conferem o que enviamos e como reagimos, não a API real. */
class SincronizacaoTest extends IntegracaoBase {

	private static final String V = "/v27.0/";

	private static final String TODOS = "INSTAGRAM,FACEBOOK,WHATSAPP";

	@Autowired
	Sincronizador sincronizador;

	@BeforeEach
	void metaFuncionando() {
		banco.update("update publicacao set proxima_execucao = null");
		META.resetAll();
		responder("GET", "oauth/access_token", "{\"access_token\":\"token-usuario-longo\",\"expires_in\":5183944}");
		responder("GET", "me/accounts", """
				{"data":[{"id":"100","name":"Imóveis Teste","access_token":"token-da-pagina",
				"instagram_business_account":{"id":"200","username":"imoveisteste"}}]}""");
		responder("GET", "me/businesses",
				"{\"data\":[{\"owned_product_catalogs\":{\"data\":[{\"id\":\"300\",\"name\":\"Catálogo\"}]}}]}");
		responder("POST", "200/media", "{\"id\":\"c1\"}");
		responder("GET", "200/media", "{\"data\":[]}");
		responder("GET", "c1", "{\"status_code\":\"FINISHED\"}");
		responder("POST", "200/media_publish", "{\"id\":\"ig1\"}");
		responder("GET", "ig1", "{\"permalink\":\"https://instagram.test/p/1\"}");
		responder("GET", "ig1/comments", "{\"data\":[]}");
		responder("POST", "ig1/comments", "{\"id\":\"com1\"}");
		responder("DELETE", "ig1", "{\"success\":true}");
		responder("POST", "100/photos", "{\"id\":\"f1\"}");
		responder("POST", "100/feed", "{\"id\":\"100_1\"}");
		responder("GET", "100/feed", "{\"data\":[]}");
		responder("GET", "100_1", "{\"permalink_url\":\"https://facebook.test/1\"}");
		responder("POST", "100_1", "{\"success\":true}");
		responder("DELETE", "100_1", "{\"success\":true}");
		responder("POST", "300/items_batch", "{\"handles\":[\"h1\"]}");
		responder("GET", "300/check_batch_request_status", "{\"data\":[{\"status\":\"finished\",\"errors_total_count\":0}]}");
	}

	@Test
	void tokensFicamCifradosNoBancoENuncaVoltamPelaApi() throws Exception {
		Conta c = conectado();
		String linha = banco.queryForMap("select * from conexao_meta where corretor_id = ?", c.id()).toString();
		assertThat(linha).doesNotContain("token-usuario-longo", "token-da-pagina");
		String app = banco.queryForMap("select * from configuracao_meta").toString();
		assertThat(app).doesNotContain("123456789", "segredo-do-app");
		String resposta = ler("/api/painel/integracoes", c).andReturn().getResponse().getContentAsString()
				+ ler("/api/painel/integracoes/meta/opcoes", c).andReturn().getResponse().getContentAsString()
				+ mvc.perform(get("/api/admin/meta").with(host(PAINEL)).session(entrar(ADMIN_EMAIL, SENHA)))
					.andReturn().getResponse().getContentAsString();
		assertThat(resposta).contains("imoveisteste").doesNotContain("token-", "segredo-do-app");
		// O token também não vai na URL, onde ficaria em logs de proxies.
		assertThat(META.getAllServeEvents()).noneMatch(e -> e.getRequest().getUrl().contains("token-da-pagina"));
	}

	@Test
	void retornoComStateErradoOuRepetidoNaoConecta() throws Exception {
		Conta c = novoCorretor();
		configurarApp();
		String state = iniciar(c);
		retorno(c, "outro-state", "invalido");
		retorno(c, state, "invalido");
		ler("/api/painel/integracoes", c).andExpect(jsonPath("$.conectado").value(false));
	}

	@Test
	void naoVinculaCanalSemContaNemWhatsappSemValor() throws Exception {
		Conta semConta = novoCorretor();
		enviar(post("/api/painel/anuncios"), semConta.sessao(), dadosAnuncio(List.of("INSTAGRAM")))
			.andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.campos.canais").exists());
		Conta c = conectado();
		var dados = dadosAnuncio(List.of("WHATSAPP"));
		dados.remove("valor");
		enviar(post("/api/painel/anuncios"), c.sessao(), dados).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.campos.canais").exists());
	}

	@Test
	void rascunhoNaoVaiParaAsRedes() throws Exception {
		Conta c = conectado();
		Long id = novoAnuncio(c, List.of(TODOS.split(",")));
		enviarFoto(c, id, imagem("jpg", 800, 600));
		META.resetRequests();
		sincronizar();
		META.verify(0, anyRequestedFor(anyUrl()));
	}

	@Test
	void publicaNosTresCanaisComFotosEmJpeg() throws Exception {
		Conta c = conectado();
		Long id = publicado(c, List.of(TODOS.split(",")), 2);
		sincronizar();

		for (String canal : TODOS.split(",")) {
			assertThat(situacao(id, canal)).as(canal).isEqualTo("PUBLICADO");
		}
		META.verify(2, postRequestedFor(urlPathEqualTo(V + "200/media")).withRequestBody(containing("is_carousel_item=true"))
			.withRequestBody(containing(".jpg"))
			.withHeader("Authorization", equalTo("Bearer token-da-pagina")));
		META.verify(1, postRequestedFor(urlPathEqualTo(V + "200/media")).withRequestBody(containing("media_type=CAROUSEL")));
		META.verify(2, postRequestedFor(urlPathEqualTo(V + "100/photos")).withRequestBody(containing("published=false"))
			.withRequestBody(containing(".jpg")));
		META.verify(1, postRequestedFor(urlPathEqualTo(V + "100/feed")).withRequestBody(containing("attached_media%5B1%5D")));
		String lote = corpoDe("300/items_batch");
		assertThat(lote).contains("\"price\":\"350000.00 BRL\"", "\"availability\":\"in stock\"", ".jpg",
				"/imovel/" + id).doesNotContain(".webp");
		ler("/api/painel/anuncios/" + id, c)
			.andExpect(jsonPath("$.publicacoes[?(@.canal=='INSTAGRAM')].link").value("https://instagram.test/p/1"));

		String jpg = lote.replaceAll("(?s).*?http://app\\.teste\\.local(/midia/[^\"]+\\.jpg).*", "$1");
		visitar(jpg, c.slug()).andExpect(status().isOk());
	}

	@Test
	void umaFotoNaoUsaCarrossel() throws Exception {
		Conta c = conectado();
		publicado(c, List.of("INSTAGRAM"), 1);
		sincronizar();
		META.verify(1, postRequestedFor(urlPathEqualTo(V + "200/media")).withRequestBody(containing("caption=")));
		META.verify(0, postRequestedFor(urlPathEqualTo(V + "200/media")).withRequestBody(containing("CAROUSEL")));
	}

	@Test
	void edicaoComentaNoInstagramEAtualizaOsOutros() throws Exception {
		Conta c = conectado();
		Long id = publicado(c, List.of(TODOS.split(",")), 1);
		sincronizar();
		META.resetRequests();

		var dados = dadosAnuncio(List.of(TODOS.split(",")));
		dados.put("valor", 320000);
		editar(c, id, dados);
		dados.put("vagas", 2);
		editar(c, id, dados);
		sincronizar();

		META.verify(1, postRequestedFor(urlPathEqualTo(V + "ig1/comments")));
		assertThat(corpoDe("ig1/comments")).contains("320.000,00", "2 vagas").doesNotContain("Descrição");
		assertThat(corpoDe("100_1")).contains("320.000,00");
		assertThat(corpoDe("300/items_batch")).contains("320000.00 BRL");
		META.verify(0, postRequestedFor(urlPathEqualTo(V + "200/media_publish")));
	}

	@Test
	void salvarSemMudarNadaNaoChamaAsRedes() throws Exception {
		Conta c = conectado();
		Long id = publicado(c, List.of(TODOS.split(",")), 1);
		sincronizar();
		META.resetRequests();
		editar(c, id, dadosAnuncio(List.of(TODOS.split(","))));
		sincronizar();
		META.verify(0, anyRequestedFor(anyUrl()));
		assertThat(situacao(id, "INSTAGRAM")).isEqualTo("PUBLICADO");
	}

	@Test
	void vendidoAvisaEmTodosOsCanais() throws Exception {
		Conta c = conectado();
		Long id = publicado(c, List.of(TODOS.split(",")), 1);
		sincronizar();
		enviar(put("/api/painel/anuncios/" + id + "/disponibilidade"), c.sessao(), Map.of("disponivel", false));
		sincronizar();
		assertThat(corpoDe("ig1/comments")).contains("Imóvel VENDIDO");
		assertThat(corpoDe("100_1")).contains("*** VENDIDO ***");
		assertThat(corpoDe("300/items_batch")).contains("out of stock");
	}

	@Test
	void desvincularRemoveSoDaqueleCanal() throws Exception {
		Conta c = conectado();
		Long id = publicado(c, List.of(TODOS.split(",")), 1);
		sincronizar();
		editar(c, id, dadosAnuncio(List.of("FACEBOOK")));
		sincronizar();
		META.verify(1, deleteRequestedFor(urlPathEqualTo(V + "ig1")));
		META.verify(0, deleteRequestedFor(urlPathEqualTo(V + "100_1")));
		assertThat(corpoDe("300/items_batch")).contains("\"method\":\"DELETE\"");
		assertThat(situacao(id, "INSTAGRAM")).isEqualTo("DESVINCULADO");
		assertThat(situacao(id, "FACEBOOK")).isEqualTo("PUBLICADO");
	}

	@Test
	void excluirAnuncioRemoveOsPostsMesmoSeARedeFalharAntes() throws Exception {
		Conta c = conectado();
		Long id = publicado(c, List.of("FACEBOOK", "INSTAGRAM"), 1);
		sincronizar();
		falhar("DELETE", "100_1", 500, 2);
		enviar(delete("/api/painel/anuncios/" + id), c.sessao(), null).andExpect(status().isNoContent());
		sincronizar();
		META.verify(1, deleteRequestedFor(urlPathEqualTo(V + "ig1")));
		ler("/api/painel/integracoes", c).andExpect(jsonPath("$.remocoesPendentes.length()").value(1));

		responder("DELETE", "100_1", "{\"success\":true}");
		adiantarFila();
		sincronizar();
		ler("/api/painel/integracoes", c).andExpect(jsonPath("$.remocoesPendentes.length()").value(0));
	}

	@Test
	void despublicarRemoveERepublicarCriaDeNovo() throws Exception {
		Conta c = conectado();
		Long id = publicado(c, List.of("FACEBOOK"), 1);
		sincronizar();
		enviar(post("/api/painel/anuncios/" + id + "/despublicar"), c.sessao(), null);
		sincronizar();
		META.verify(1, deleteRequestedFor(urlPathEqualTo(V + "100_1")));
		assertThat(situacao(id, "FACEBOOK")).isEqualTo("AGUARDANDO");
		enviar(post("/api/painel/anuncios/" + id + "/publicar"), c.sessao(), null);
		sincronizar();
		META.verify(2, postRequestedFor(urlPathEqualTo(V + "100/feed")));
	}

	@Test
	void tokenRevogadoPedeReconexaoERetomaDepois() throws Exception {
		Conta c = conectado();
		falhar("POST", "100/photos", 400, 190);
		Long id = publicado(c, List.of("FACEBOOK"), 1);
		sincronizar();
		assertThat(situacao(id, "FACEBOOK")).isEqualTo("RECONECTAR");
		ler("/api/painel/integracoes", c).andExpect(jsonPath("$.reconectar").value(true));

		responder("POST", "100/photos", "{\"id\":\"f1\"}");
		conectar(c);
		sincronizar();
		assertThat(situacao(id, "FACEBOOK")).isEqualTo("PUBLICADO");
	}

	@Test
	void falhaTemporariaTentaDeNovoSemReenviarFotos() throws Exception {
		Conta c = conectado();
		falhar("POST", "100/feed", 400, 4);
		Long id = publicado(c, List.of("FACEBOOK"), 2);
		sincronizar();
		assertThat(situacao(id, "FACEBOOK")).isEqualTo("PENDENTE");
		assertThat(sincronizador.executarPendentes()).as("espera antes de repetir").isZero();
		responder("POST", "100/feed", "{\"id\":\"100_1\"}");
		adiantarFila();
		sincronizar();
		assertThat(situacao(id, "FACEBOOK")).isEqualTo("PUBLICADO");
		META.verify(2, postRequestedFor(urlPathEqualTo(V + "100/photos")));
	}

	@Test
	void conteudoRecusadoMostraErroEPermiteTentarNovamente() throws Exception {
		Conta c = conectado();
		falhar("POST", "200/media", 400, 36003);
		Long id = publicado(c, List.of("INSTAGRAM"), 1);
		sincronizar();
		ler("/api/painel/anuncios/" + id, c).andExpect(jsonPath("$.publicacoes[0].situacao").value("ERRO"))
			.andExpect(jsonPath("$.publicacoes[0].erro").value(org.hamcrest.Matchers.containsString("falha simulada")));
		responder("POST", "200/media", "{\"id\":\"c1\"}");
		enviar(post("/api/painel/anuncios/" + id + "/publicacoes/INSTAGRAM/tentar"), c.sessao(), null).andExpect(status().isOk());
		sincronizar();
		assertThat(situacao(id, "INSTAGRAM")).isEqualTo("PUBLICADO");
	}

	@Test
	void respostaPerdidaNaoDuplicaOPost() throws Exception {
		Conta c = conectado();
		META.stubFor(WireMock.post(urlPathEqualTo(V + "100/feed")).willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)));
		META.stubFor(WireMock.post(urlPathEqualTo(V + "200/media_publish")).willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)));
		Long id = publicado(c, List.of("FACEBOOK", "INSTAGRAM"), 1);
		sincronizar();
		String url = "http://" + c.slug() + ".teste.local/imovel/" + id;
		// Um anúncio cujo número começa igual não pode ser confundido com este.
		responder("GET", "100/feed", "{\"data\":[{\"id\":\"100_9\",\"message\":\"" + url + "9\"},{\"id\":\"100_1\",\"message\":\"x " + url + "\"}]}");
		responder("GET", "200/media", "{\"data\":[{\"id\":\"ig1\",\"caption\":\"x " + url + "\",\"permalink\":\"https://instagram.test/p/1\"}]}");
		META.resetRequests();
		adiantarFila();
		sincronizar();
		META.verify(0, postRequestedFor(urlPathMatching(V + "(100/feed|200/media_publish)")));
		assertThat(banco.queryForList("select id_externo from publicacao where anuncio_id = ? order by canal", String.class, id))
			.containsExactly("100_1", "ig1");
	}

	@Test
	void instagramEsperaOProcessamentoDasFotos() throws Exception {
		Conta c = conectado();
		responder("GET", "c1", "{\"status_code\":\"IN_PROGRESS\"}");
		Long id = publicado(c, List.of("INSTAGRAM"), 1);
		sincronizar();
		META.verify(0, postRequestedFor(urlPathEqualTo(V + "200/media_publish")));
		responder("GET", "c1", "{\"status_code\":\"FINISHED\"}");
		adiantarFila();
		sincronizar();
		assertThat(situacao(id, "INSTAGRAM")).isEqualTo("PUBLICADO");
		META.verify(1, postRequestedFor(urlPathEqualTo(V + "200/media")));
	}

	@Test
	void catalogoRecusaItemEMostraMotivo() throws Exception {
		Conta c = conectado();
		responder("GET", "300/check_batch_request_status",
				"{\"data\":[{\"status\":\"finished\",\"errors_total_count\":1,\"errors\":[{\"message\":\"imagem inválida\"}]}]}");
		Long id = publicado(c, List.of("WHATSAPP"), 1);
		sincronizar();
		ler("/api/painel/anuncios/" + id, c).andExpect(jsonPath("$.publicacoes[0].situacao").value("ERRO"))
			.andExpect(jsonPath("$.publicacoes[0].erro").value(org.hamcrest.Matchers.containsString("imagem inválida")));
	}

	@Test
	void postApagadoNaRedeSoVoltaSeOCorretorPedir() throws Exception {
		Conta c = conectado();
		Long id = publicado(c, List.of("FACEBOOK"), 1);
		sincronizar();
		META.stubFor(WireMock.post(urlPathEqualTo(V + "100_1")).willReturn(aResponse().withStatus(400)
			.withBody("{\"error\":{\"code\":100,\"error_subcode\":33,\"message\":\"does not exist\"}}")));
		var dados = dadosAnuncio(List.of("FACEBOOK"));
		dados.put("valor", 1000);
		editar(c, id, dados);
		sincronizar();
		assertThat(situacao(id, "FACEBOOK")).isEqualTo("ERRO");
		META.verify(1, postRequestedFor(urlPathEqualTo(V + "100/feed")));
		enviar(post("/api/painel/anuncios/" + id + "/publicacoes/FACEBOOK/tentar"), c.sessao(), null);
		sincronizar();
		META.verify(2, postRequestedFor(urlPathEqualTo(V + "100/feed")));
	}

	@Test
	void edicaoFeitaDuranteAPublicacaoNaoSePerde() throws Exception {
		Conta c = conectado();
		META.stubFor(WireMock.post(urlPathEqualTo(V + "100/feed")).willReturn(okJson("{\"id\":\"100_1\"}").withFixedDelay(1500)));
		Long id = publicado(c, List.of("FACEBOOK"), 1);
		Thread worker = Thread.ofVirtual().start(sincronizador::executarPendentes);
		org.awaitility.Awaitility.await().until(() -> !META.findAll(postRequestedFor(urlPathEqualTo(V + "100/photos"))).isEmpty());
		var dados = dadosAnuncio(List.of("FACEBOOK"));
		dados.put("valor", 299000);
		editar(c, id, dados).andExpect(status().isOk());
		worker.join();
		sincronizar();
		assertThat(corpoDe("100_1")).contains("299.000,00");
		assertThat(situacao(id, "FACEBOOK")).isEqualTo("PUBLICADO");
	}

	@Test
	void corretorSuspensoTemASincronizacaoPausada() throws Exception {
		Conta c = conectado();
		publicado(c, List.of("FACEBOOK"), 1);
		META.resetRequests();
		enviar(put("/api/admin/corretores/" + c.id() + "/situacao"), entrar(ADMIN_EMAIL, SENHA), Map.of("ativo", false));
		sincronizar();
		META.verify(0, anyRequestedFor(anyUrl()));
	}

	// ---- apoio

	private Conta conectado() throws Exception {
		Conta c = novoCorretor();
		configurarApp();
		conectar(c);
		enviar(put("/api/painel/integracoes/meta/selecao"), c.sessao(), Map.of("paginaId", "100", "catalogoId", "300"))
			.andExpect(status().isOk());
		META.resetRequests();
		return c;
	}

	private void configurarApp() throws Exception {
		enviar(put("/api/admin/meta"), entrar(ADMIN_EMAIL, SENHA), Map.of("appId", "123456789", "appSecret", "segredo-do-app"))
			.andExpect(status().isOk());
	}

	private void conectar(Conta c) throws Exception {
		retorno(c, iniciar(c), "ok");
	}

	private String iniciar(Conta c) throws Exception {
		String url = corpo(enviar(post("/api/painel/integracoes/meta/iniciar"), c.sessao(), null)).path("url").asString();
		return URI.create(url).getQuery().replaceAll(".*state=([^&]+).*", "$1");
	}

	private void retorno(Conta c, String state, String esperado) throws Exception {
		MockHttpSession sessao = c.sessao();
		String destino = mvc
			.perform(get("/api/painel/integracoes/meta/retorno").param("code", "abc").param("state", state)
				.with(host(PAINEL)).session(sessao))
			.andReturn().getResponse().getRedirectedUrl();
		assertThat(destino).endsWith("resultado=" + esperado);
	}

	private void sincronizar() {
		for (int i = 0; i < 10 && sincronizador.executarPendentes() > 0; i++) {
			// repete até a fila esvaziar
		}
	}

	private void adiantarFila() {
		banco.update("update publicacao set proxima_execucao = '2020-01-01' where proxima_execucao is not null");
	}

	private String situacao(Long anuncio, String canal) {
		return banco.queryForObject("select situacao from publicacao where anuncio_id = ? and canal = ?", String.class, anuncio, canal);
	}

	/** Corpo decodificado da última chamada POST ao caminho. */
	private String corpoDe(String caminho) {
		var pedidos = META.findAll(postRequestedFor(urlPathEqualTo(V + caminho)));
		assertThat(pedidos).as("POST " + caminho).isNotEmpty();
		return URLDecoder.decode(pedidos.getLast().getBodyAsString(), StandardCharsets.UTF_8);
	}

	private static void responder(String metodo, String caminho, String corpo) {
		META.stubFor(WireMock.request(metodo, urlPathEqualTo(V + caminho)).willReturn(okJson(corpo)));
	}

	private static void falhar(String metodo, String caminho, int http, int codigo) {
		META.stubFor(WireMock.request(metodo, urlPathEqualTo(V + caminho)).willReturn(aResponse().withStatus(http)
			.withBody("{\"error\":{\"code\":" + codigo + ",\"message\":\"falha simulada\"}}")));
	}

}
