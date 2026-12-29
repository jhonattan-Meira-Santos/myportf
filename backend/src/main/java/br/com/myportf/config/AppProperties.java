package br.com.myportf.config;

import java.nio.file.Path;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app")
public record AppProperties(
		String esquema,
		String baseDomain,
		String portaPublica,
		String midiaUrl,
		boolean cookieSeguro,
		String adminEmail,
		String adminSenha,
		String cryptoKey,
		Fotos fotos,
		Sync sync,
		Meta meta) {

	public static final String SUBDOMINIO_PAINEL = "app";

	/** O diretório é texto porque o Spring não converte caminhos com "../" para Path em aplicações web. */
	public record Fotos(String diretorio, int maximoPorAnuncio, long maximoPixels, float qualidadeWebp) {

		public Path caminho() {
			return Path.of(diretorio).toAbsolutePath().normalize();
		}

	}

	public record Sync(boolean ativo, Duration intervalo, Duration atrasoPublicacao, Duration atrasoEdicao) {
	}

	public record Meta(String graphUrl, String dialogUrl, String versao, String escopos,
			int instagramMaxFotos, int facebookMaxFotos, int whatsappMaxFotos) {
	}

	public String urlPainel() {
		return urlDoSubdominio(SUBDOMINIO_PAINEL);
	}

	public String urlDoSubdominio(String subdominio) {
		String porta = portaPublica == null || portaPublica.isBlank() ? "" : ":" + portaPublica;
		return esquema + "://" + subdominio + "." + baseDomain + porta;
	}

	/** Endereço público das fotos, usado pela Meta para baixá-las. */
	public String urlMidia(String arquivo) {
		String base = midiaUrl == null || midiaUrl.isBlank() ? urlPainel() : midiaUrl.replaceAll("/+$", "");
		return base + "/midia/" + arquivo;
	}

}
