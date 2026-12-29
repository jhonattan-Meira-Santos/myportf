package br.com.myportf;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.ImageIO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.testcontainers.mysql.MySQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Sobe a aplicação uma vez, com MySQL real. Cada teste cria os próprios corretores. */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class IntegracaoBase {

	protected static final String PAINEL = "app.teste.local";

	protected static final String ADMIN_EMAIL = "admin@teste.local";

	protected static final String SENHA = "senha-de-teste";

	/** Dados em memória e sem log binário: o banco é descartável e sobe bem mais rápido. */
	private static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4")
		.withTmpFs(Map.of("/var/lib/mysql", "rw"))
		.withCommand("--skip-log-bin", "--innodb-flush-log-at-trx-commit=0", "--innodb-doublewrite=0");

	protected static final Path FOTOS;

	protected static final com.github.tomakehurst.wiremock.WireMockServer META = new com.github.tomakehurst.wiremock.WireMockServer(
			com.github.tomakehurst.wiremock.core.WireMockConfiguration.options().dynamicPort());

	private static final AtomicInteger SEQUENCIA = new AtomicInteger();

	static {
		MYSQL.start();
		META.start();
		try {
			FOTOS = Files.createTempDirectory("myportf-fotos");
		}
		catch (java.io.IOException e) {
			throw new ExceptionInInitializerError(e);
		}
	}

	@DynamicPropertySource
	static void propriedades(DynamicPropertyRegistry r) {
		r.add("spring.config.import", () -> "");
		r.add("spring.datasource.url", () -> MYSQL.getJdbcUrl() + "?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true");
		r.add("spring.datasource.username", MYSQL::getUsername);
		r.add("spring.datasource.password", MYSQL::getPassword);
		r.add("app.base-domain", () -> "teste.local");
		r.add("app.porta-publica", () -> "");
		r.add("app.admin-email", () -> ADMIN_EMAIL);
		r.add("app.admin-senha", () -> SENHA);
		r.add("app.crypto-key", () -> "1:" + java.util.Base64.getEncoder().encodeToString(new byte[32]));
		r.add("app.fotos.diretorio", FOTOS::toString);
		r.add("app.fotos.maximo-por-anuncio", () -> 5);
		r.add("app.sync.ativo", () -> false);
		r.add("app.sync.atraso-publicacao", () -> "0s");
		r.add("app.sync.atraso-edicao", () -> "0s");
		r.add("app.meta.graph-url", META::baseUrl);
	}

	@Autowired
	protected MockMvc mvc;

	@Autowired
	protected JdbcTemplate banco;

	@Autowired
	protected JsonMapper json;

	public record Conta(Long id, String slug, String email, MockHttpSession sessao) {
	}

	protected MockHttpSession entrar(String email, String senha) throws Exception {
		return (MockHttpSession) mvc
			.perform(post("/api/auth/login").with(csrf())
				.with(host(PAINEL))
				.contentType(MediaType.APPLICATION_JSON)
				.content(json.writeValueAsString(Map.of("email", email, "senha", senha))))
			.andExpect(status().isOk())
			.andReturn()
			.getRequest()
			.getSession();
	}

	protected Conta novoCorretor() throws Exception {
		String slug = "corretor-" + SEQUENCIA.incrementAndGet();
		String email = slug + "@teste.local";
		JsonNode criado = corpo(enviar(post("/api/admin/corretores"), entrar(ADMIN_EMAIL, SENHA),
				Map.of("nome", "Corretor " + slug, "email", email, "slug", slug))
			.andExpect(status().isCreated()));
		String link = criado.path("linkConvite").asString();
		String token = link.substring(link.lastIndexOf('/') + 1);
		enviar(post("/api/auth/convite/" + token), new MockHttpSession(), Map.of("senha", SENHA))
			.andExpect(status().isNoContent());
		return new Conta(criado.path("corretor").path("id").asLong(), slug, email, entrar(email, SENHA));
	}

	protected static Map<String, Object> dadosAnuncio(List<String> canais) {
		Map<String, Object> d = new LinkedHashMap<>();
		d.put("titulo", "Apartamento no Centro");
		d.put("descricao", "Amplo e iluminado.");
		d.put("finalidade", "VENDA");
		d.put("tipoImovel", "APARTAMENTO");
		d.put("valor", 350000);
		d.put("logradouro", "Rua das Flores");
		d.put("bairro", "Centro");
		d.put("cidade", "Campinas");
		d.put("uf", "SP");
		d.put("quartos", 3);
		d.put("banheiros", 2);
		d.put("vagas", 1);
		d.put("disponivel", true);
		d.put("canais", canais);
		return d;
	}

	protected Long novoAnuncio(Conta conta, List<String> canais) throws Exception {
		return corpo(enviar(post("/api/painel/anuncios"), conta.sessao(), dadosAnuncio(canais))
			.andExpect(status().isCreated())).path("id").asLong();
	}

	protected ResultActions enviarFoto(Conta conta, Long anuncio, byte[] conteudo) throws Exception {
		return mvc.perform(multipart("/api/painel/anuncios/" + anuncio + "/fotos")
			.file(new MockMultipartFile("arquivo", "foto.jpg", "image/jpeg", conteudo))
			.with(csrf())
			.with(host(PAINEL))
			.session(conta.sessao()));
	}

	protected Long publicado(Conta conta, List<String> canais, int fotos) throws Exception {
		Long id = novoAnuncio(conta, canais);
		for (int i = 0; i < fotos; i++) {
			enviarFoto(conta, id, imagem("jpg", 800, 600)).andExpect(status().isCreated());
		}
		enviar(post("/api/painel/anuncios/" + id + "/publicar"), conta.sessao(), null).andExpect(status().isOk());
		return id;
	}

	protected ResultActions enviar(AbstractMockHttpServletRequestBuilder<?> pedido, MockHttpSession sessao, Object corpo)
			throws Exception {
		pedido.with(csrf()).with(host(PAINEL)).session(sessao);
		if (corpo != null) {
			pedido.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(corpo));
		}
		return mvc.perform(pedido);
	}

	protected ResultActions ler(String caminho, Conta conta) throws Exception {
		return mvc.perform(get(caminho).with(host(PAINEL)).session(conta.sessao()));
	}

	protected ResultActions visitar(String caminho, String slug) throws Exception {
		return mvc.perform(get(caminho).with(host(slug + ".teste.local")));
	}

	protected ResultActions editar(Conta conta, Long id, Map<String, Object> dados) throws Exception {
		return enviar(put("/api/painel/anuncios/" + id), conta.sessao(), dados);
	}

	protected JsonNode corpo(ResultActions resultado) throws Exception {
		return json.readTree(resultado.andReturn().getResponse().getContentAsByteArray());
	}

	protected static org.springframework.test.web.servlet.request.RequestPostProcessor host(String nome) {
		return r -> {
			r.setServerName(nome);
			return r;
		};
	}

	protected static byte[] imagem(String formato, int largura, int altura) throws Exception {
		BufferedImage imagem = new BufferedImage(largura, altura, BufferedImage.TYPE_INT_RGB);
		var g = imagem.createGraphics();
		g.setColor(Color.ORANGE);
		g.fillRect(0, 0, largura, altura);
		g.dispose();
		ByteArrayOutputStream saida = new ByteArrayOutputStream();
		if (!ImageIO.write(imagem, formato, saida)) {
			throw new IllegalStateException("Sem gravador para " + formato);
		}
		return saida.toByteArray();
	}

}
