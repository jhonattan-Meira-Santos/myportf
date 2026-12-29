package br.com.myportf;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;

class AcessoTest extends IntegracaoBase {

	@Test
	void corretorNaoAlcancaNadaDeOutroCorretor() throws Exception {
		Conta dono = novoCorretor();
		Conta intruso = novoCorretor();
		Long anuncio = publicado(dono, List.of(), 2);
		Long foto = corpo(ler("/api/painel/anuncios/" + anuncio, dono)).path("fotos").path(0).path("id").asLong();
		Long condominio = corpo(enviar(post("/api/painel/condominios"), dono.sessao(),
				Map.of("nome", "Residencial", "comodidades", List.of(1)))).path("id").asLong();
		String a = "/api/painel/anuncios/" + anuncio;
		String c = "/api/painel/condominios/" + condominio;
		MockHttpSession s = intruso.sessao();

		ler(a, intruso).andExpect(status().isNotFound());
		editar(intruso, anuncio, dadosAnuncio(List.of())).andExpect(status().isNotFound());
		enviar(delete(a), s, null).andExpect(status().isNotFound());
		enviar(post(a + "/publicar"), s, null).andExpect(status().isNotFound());
		enviar(post(a + "/despublicar"), s, null).andExpect(status().isNotFound());
		enviar(put(a + "/disponibilidade"), s, Map.of("disponivel", false)).andExpect(status().isNotFound());
		enviarFoto(intruso, anuncio, imagem("jpg", 800, 600)).andExpect(status().isNotFound());
		enviar(delete(a + "/fotos/" + foto), s, null).andExpect(status().isNotFound());
		enviar(put(a + "/fotos/ordem"), s, List.of(foto)).andExpect(status().isNotFound());
		enviar(post(a + "/publicacoes/INSTAGRAM/tentar"), s, null).andExpect(status().isNotFound());
		ler(c, intruso).andExpect(status().isNotFound());
		enviar(put(c), s, Map.of("nome", "X", "comodidades", List.of())).andExpect(status().isNotFound());
		enviar(delete(c), s, null).andExpect(status().isNotFound());
		ler("/api/painel/anuncios", intruso).andExpect(jsonPath("$.total").value(0));
		ler("/api/painel/condominios", intruso).andExpect(jsonPath("$.length()").value(0));

		// Foto de outro anúncio, mesmo pelo caminho de um anúncio próprio
		Long proprio = novoAnuncio(intruso, List.of());
		enviar(delete("/api/painel/anuncios/" + proprio + "/fotos/" + foto), s, null).andExpect(status().isNotFound());
		// Condomínio alheio não pode ser vinculado
		var dados = dadosAnuncio(List.of());
		dados.put("condominioId", condominio);
		editar(intruso, proprio, dados).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.campos.condominioId").exists());

		ler(a, dono).andExpect(status().isOk()).andExpect(jsonPath("$.fotos.length()").value(2));
	}

	@Test
	void comodidadeCriadaPorUmCorretorNaoApareceParaOutro() throws Exception {
		Conta a = novoCorretor();
		Conta b = novoCorretor();
		Long id = corpo(enviar(post("/api/painel/comodidades"), a.sessao(), Map.of("nome", "Heliponto"))).path("id").asLong();
		assertThat(ler("/api/painel/comodidades", a).andReturn().getResponse().getContentAsString()).contains("Heliponto");
		assertThat(ler("/api/painel/comodidades", b).andReturn().getResponse().getContentAsString()).doesNotContain("Heliponto");
		enviar(post("/api/painel/condominios"), b.sessao(), Map.of("nome", "X", "comodidades", List.of(id)))
			.andExpect(status().isUnprocessableContent());
	}

	@Test
	void papeisSaoSeparados() throws Exception {
		Conta corretor = novoCorretor();
		ler("/api/admin/corretores", corretor).andExpect(status().isForbidden());
		MockHttpSession admin = entrar(ADMIN_EMAIL, SENHA);
		mvc.perform(get("/api/painel/anuncios").with(host(PAINEL)).session(admin)).andExpect(status().isForbidden());
		mvc.perform(get("/api/painel/anuncios").with(host(PAINEL))).andExpect(status().isUnauthorized());
	}

	@Test
	void cadaSubdominioMostraSoOProprioCatalogo() throws Exception {
		Conta a = novoCorretor();
		Conta b = novoCorretor();
		Long publicado = publicado(a, List.of(), 1);
		Long rascunho = novoAnuncio(a, List.of());

		visitar("/api/vitrine/imoveis", a.slug()).andExpect(jsonPath("$.total").value(1))
			.andExpect(jsonPath("$.itens[0].id").value(publicado));
		visitar("/api/vitrine/imoveis", b.slug()).andExpect(jsonPath("$.total").value(0));
		visitar("/api/vitrine/imoveis/" + publicado, a.slug()).andExpect(status().isOk());
		visitar("/api/vitrine/imoveis/" + publicado, b.slug()).andExpect(status().isNotFound());
		visitar("/api/vitrine/imoveis/" + rascunho, a.slug()).andExpect(status().isNotFound());
		visitar("/api/vitrine", "nao-existe").andExpect(status().isNotFound());
	}

	@Test
	void painelEVitrineSoRespondemNoProprioEndereco() throws Exception {
		Conta a = novoCorretor();
		mvc.perform(get("/api/painel/anuncios").with(host(a.slug() + ".teste.local")).session(a.sessao()))
			.andExpect(status().isNotFound());
		mvc.perform(get("/api/vitrine").with(host(PAINEL))).andExpect(status().isNotFound());
		mvc.perform(get("/api/contexto").with(host("teste.local"))).andExpect(jsonPath("$.tipo").value("RAIZ"));
	}

	@Test
	void suspenderDerrubaSessaoLoginEVitrine() throws Exception {
		Conta a = novoCorretor();
		enviar(put("/api/admin/corretores/" + a.id() + "/situacao"), entrar(ADMIN_EMAIL, SENHA), Map.of("ativo", false))
			.andExpect(status().isOk());
		ler("/api/painel/anuncios", a).andExpect(status().isUnauthorized());
		visitar("/api/vitrine", a.slug()).andExpect(status().isNotFound());
		login(a.email(), SENHA).andExpect(status().isUnauthorized());
	}

	@Test
	void conviteValeUmaVezEDerrubaSessoesAntigas() throws Exception {
		Conta a = novoCorretor();
		String link = corpo(enviar(post("/api/admin/corretores/" + a.id() + "/convite"), entrar(ADMIN_EMAIL, SENHA), null))
			.path("linkConvite")
			.asString();
		String caminho = "/api/auth/convite/" + link.substring(link.lastIndexOf('/') + 1);
		enviar(post(caminho), new MockHttpSession(), Map.of("senha", "curta")).andExpect(status().isUnprocessableContent());
		enviar(post(caminho), new MockHttpSession(), Map.of("senha", "outra-senha")).andExpect(status().isNoContent());
		enviar(post(caminho), new MockHttpSession(), Map.of("senha", "terceira-senha")).andExpect(status().isNotFound());
		ler("/api/painel/anuncios", a).andExpect(status().isUnauthorized());
		entrar(a.email(), "outra-senha");
	}

	@Test
	void slugReservadoOuRepetidoERecusado() throws Exception {
		Conta a = novoCorretor();
		MockHttpSession admin = entrar(ADMIN_EMAIL, SENHA);
		for (String slug : List.of("app", "www", a.slug(), "Com Espaco", "-inicio", "ab")) {
			enviar(post("/api/admin/corretores"), admin, Map.of("nome", "X", "email", "x@teste.local", "slug", slug))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.campos.slug").exists());
		}
	}

	@Test
	void bloqueiaDepoisDeCincoSenhasErradas() throws Exception {
		Conta a = novoCorretor();
		for (int i = 0; i < 5; i++) {
			login(a.email(), "errada").andExpect(status().isUnauthorized());
		}
		login(a.email(), SENHA).andExpect(status().isUnprocessableContent());
	}

	@Test
	void exigeTokenCsrf() throws Exception {
		Conta a = novoCorretor();
		mvc.perform(multipart("/api/painel/perfil/foto").file(new MockMultipartFile("arquivo", new byte[1]))
			.with(host(PAINEL))
			.session(a.sessao())).andExpect(status().isForbidden());
	}

	private org.springframework.test.web.servlet.ResultActions login(String email, String senha) throws Exception {
		return mvc.perform(post("/api/auth/login").with(csrf())
			.with(host(PAINEL))
			.contentType(MediaType.APPLICATION_JSON)
			.content(json.writeValueAsString(Map.of("email", email, "senha", senha))));
	}

}
