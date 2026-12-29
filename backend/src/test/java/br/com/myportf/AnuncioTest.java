package br.com.myportf;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

class AnuncioTest extends IntegracaoBase {

	@Test
	void valoresOpcionaisPodemFaltarMasIptuExigePeriodicidade() throws Exception {
		Conta c = novoCorretor();
		var dados = dadosAnuncio(List.of());
		dados.remove("valor");
		enviar(post("/api/painel/anuncios"), c.sessao(), dados).andExpect(status().isCreated())
			.andExpect(jsonPath("$.valor").isEmpty())
			.andExpect(jsonPath("$.status").value("RASCUNHO"));
		dados.put("valorIptu", 1200);
		enviar(post("/api/painel/anuncios"), c.sessao(), dados).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.campos.iptuPeriodicidade").exists());
		dados.put("iptuPeriodicidade", "ANUAL");
		enviar(post("/api/painel/anuncios"), c.sessao(), dados).andExpect(status().isCreated())
			.andExpect(jsonPath("$.iptuPeriodicidade").value("ANUAL"));
	}

	@Test
	void fotoDeCelularViraWebpNaPosicaoCertaESemMetadados() throws Exception {
		Conta c = novoCorretor();
		Long id = novoAnuncio(c, List.of());
		byte[] original = comExif(imagem("jpg", 3000, 2000));
		assertThat(new String(original, StandardCharsets.ISO_8859_1)).contains("GPS-SECRETO");
		var foto = corpo(enviarFoto(c, id, original).andExpect(status().isCreated()));

		Path grande = arquivo(foto.path("url").asString());
		Path mini = arquivo(foto.path("miniatura").asString());
		assertThat(ehWebp(grande)).isTrue();
		assertThat(ehWebp(mini)).isTrue();
		assertThat(Files.readString(grande, StandardCharsets.ISO_8859_1)).doesNotContain("GPS-SECRETO", "EXIF");
		assertThat(foto.path("largura").asInt()).as("girada conforme o EXIF").isEqualTo(1280);
		assertThat(foto.path("altura").asInt()).isEqualTo(1920);
		visitar(foto.path("url").asString(), c.slug()).andExpect(status().isOk())
			.andExpect(header().string("Content-Type", "image/webp"));

		enviar(delete("/api/painel/anuncios/" + id + "/fotos/" + foto.path("id").asLong()), c.sessao(), null)
			.andExpect(status().isNoContent());
		assertThat(grande).doesNotExist();
		assertThat(mini).doesNotExist();
	}

	@Test
	void aceitaPngEWebpERecusaOutrosArquivos() throws Exception {
		Conta c = novoCorretor();
		Long id = novoAnuncio(c, List.of());
		enviarFoto(c, id, imagem("png", 800, 600)).andExpect(status().isCreated());
		enviarFoto(c, id, imagem("webp", 800, 600)).andExpect(status().isCreated());
		enviarFoto(c, id, imagem("gif", 800, 600)).andExpect(status().isUnprocessableContent());
		enviarFoto(c, id, "<script>".getBytes()).andExpect(status().isUnprocessableContent());
		enviarFoto(c, id, imagem("jpg", 200, 200)).andExpect(status().isUnprocessableContent());
	}

	@Test
	void enviosSimultaneosNaoPassamDoLimite() throws Exception {
		Conta c = novoCorretor();
		Long id = novoAnuncio(c, List.of());
		byte[] foto = imagem("jpg", 640, 480);
		List<Callable<Integer>> envios = new ArrayList<>();
		for (int i = 0; i < 9; i++) {
			envios.add(() -> enviarFoto(c, id, foto).andReturn().getResponse().getStatus());
		}
		List<Integer> respostas = new ArrayList<>();
		try (var executor = Executors.newFixedThreadPool(9)) {
			for (var f : executor.invokeAll(envios)) {
				respostas.add(f.get());
			}
		}
		assertThat(respostas.stream().filter(s -> s == 201).count()).isEqualTo(5);
		assertThat(respostas.stream().filter(s -> s == 422).count()).isEqualTo(4);
		assertThat(banco.queryForObject("select count(*) from anuncio_foto where anuncio_id = ?", Integer.class, id))
			.isEqualTo(5);
	}

	@Test
	void publicarExigeFotoEAOrdemDefineACapa() throws Exception {
		Conta c = novoCorretor();
		Long id = novoAnuncio(c, List.of());
		enviar(post("/api/painel/anuncios/" + id + "/publicar"), c.sessao(), null).andExpect(status().isUnprocessableContent());
		Long a = corpo(enviarFoto(c, id, imagem("jpg", 800, 600))).path("id").asLong();
		var fotoB = corpo(enviarFoto(c, id, imagem("jpg", 800, 600)));
		Long b = fotoB.path("id").asLong();
		enviar(put("/api/painel/anuncios/" + id + "/fotos/ordem"), c.sessao(), List.of(b, a)).andExpect(status().isOk());
		enviar(put("/api/painel/anuncios/" + id + "/fotos/ordem"), c.sessao(), List.of(b)).andExpect(status().isUnprocessableContent());
		enviar(post("/api/painel/anuncios/" + id + "/publicar"), c.sessao(), null).andExpect(status().isOk());
		visitar("/api/vitrine/imoveis", c.slug())
			.andExpect(jsonPath("$.itens[0].capa").value(fotoB.path("miniatura").asString()));
	}

	@Test
	void vitrineFiltraEMostraVendidoPorUltimo() throws Exception {
		Conta c = novoCorretor();
		Long vendido = publicado(c, List.of(), 1);
		Long outro = publicado(c, List.of(), 1);
		enviar(put("/api/painel/anuncios/" + outro + "/disponibilidade"), c.sessao(), Map.of("disponivel", false));
		visitar("/api/vitrine/imoveis", c.slug()).andExpect(jsonPath("$.itens[1].id").value(outro))
			.andExpect(jsonPath("$.itens[1].disponivel").value(false));
		visitar("/api/vitrine/imoveis?soDisponiveis=true", c.slug()).andExpect(jsonPath("$.total").value(1))
			.andExpect(jsonPath("$.itens[0].id").value(vendido));
		visitar("/api/vitrine/imoveis?finalidade=ALUGUEL", c.slug()).andExpect(jsonPath("$.total").value(0));
		visitar("/api/vitrine/imoveis?cidade=Campinas&quartos=3&minimo=300000&maximo=400000&tipo=APARTAMENTO", c.slug())
			.andExpect(jsonPath("$.total").value(2));
		visitar("/api/vitrine/imoveis?minimo=400000", c.slug()).andExpect(jsonPath("$.total").value(0));
	}

	@Test
	void paginaDoImovelTemPreviaDeLinkEscapada() throws Exception {
		Conta c = novoCorretor();
		Long id = publicado(c, List.of(), 1);
		var dados = dadosAnuncio(List.of());
		dados.put("titulo", "Casa \"linda\" <script>alert(1)</script>");
		editar(c, id, dados).andExpect(status().isOk());
		String html = visitar("/imovel/" + id, c.slug()).andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString(StandardCharsets.UTF_8);
		assertThat(html).contains("og:title", "&lt;script&gt;", "http://" + c.slug() + ".teste.local/imovel/" + id)
			.doesNotContain("<script>alert");
		String capa = html.replaceAll("(?s).*og:image\" content=\"http://app\\.teste\\.local([^\"]+)\".*", "$1");
		assertThat(capa).endsWith(".jpg");
		visitar(capa, c.slug()).andExpect(status().isOk()).andExpect(header().string("Content-Type", "image/jpeg"));
		visitar("/imovel/999999", c.slug()).andExpect(status().isNotFound());
	}

	@Test
	void enderecoInexistenteMostraPaginaNoNavegadorEJsonNaApi() throws Exception {
		Conta c = novoCorretor();
		var navegador = org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/nao-existe")
			.accept("text/html")
			.with(host(c.slug() + ".teste.local"));
		assertThat(mvc.perform(navegador).andExpect(status().isNotFound()).andReturn().getResponse().getContentAsString())
			.contains("id=\"app\"");
		visitar("/api/nao-existe", c.slug()).andExpect(status().isNotFound()).andExpect(jsonPath("$.detail").exists());
	}

	@Test
	void condominioEmUsoNaoPodeSerExcluido() throws Exception {
		Conta c = novoCorretor();
		Long condominio = corpo(enviar(post("/api/painel/condominios"), c.sessao(),
				Map.of("nome", "Residencial Sol", "comodidades", List.of(1, 11)))).path("id").asLong();
		Long id = publicado(c, List.of(), 1);
		var dados = dadosAnuncio(List.of());
		dados.put("condominioId", condominio);
		editar(c, id, dados).andExpect(status().isOk());
		visitar("/api/vitrine/imoveis/" + id, c.slug()).andExpect(jsonPath("$.condominio.nome").value("Residencial Sol"))
			.andExpect(jsonPath("$.condominio.comodidades.length()").value(2));
		enviar(delete("/api/painel/condominios/" + condominio), c.sessao(), null).andExpect(status().isUnprocessableContent());
		enviar(delete("/api/painel/anuncios/" + id), c.sessao(), null).andExpect(status().isNoContent());
		enviar(delete("/api/painel/condominios/" + condominio), c.sessao(), null).andExpect(status().isNoContent());
	}

	private static Path arquivo(String url) {
		return FOTOS.resolve(url.substring("/midia/".length()));
	}

	private static boolean ehWebp(Path arquivo) throws Exception {
		String inicio = new String(Files.readAllBytes(arquivo), 0, 12, StandardCharsets.ISO_8859_1);
		return inicio.startsWith("RIFF") && inicio.endsWith("WEBP");
	}

	/** Bloco EXIF com orientação 6 (câmera girada 90 graus) e um marcador reconhecível. */
	private static byte[] comExif(byte[] jpeg) {
		byte[] dados = ("Exif\0\0MM\0*\0\0\0\u0008\0\u0001" + "\u0001\u0012\0\u0003\0\0\0\u0001\0\u0006\0\0"
				+ "\0\0\0\0GPS-SECRETO").getBytes(StandardCharsets.ISO_8859_1);
		int tamanho = dados.length + 2;
		ByteArrayOutputStream saida = new ByteArrayOutputStream();
		saida.write(jpeg, 0, 2);
		saida.write(0xFF);
		saida.write(0xE1);
		saida.write(tamanho >> 8);
		saida.write(tamanho & 0xFF);
		saida.writeBytes(dados);
		saida.write(jpeg, 2, jpeg.length - 2);
		return saida.toByteArray();
	}

}
