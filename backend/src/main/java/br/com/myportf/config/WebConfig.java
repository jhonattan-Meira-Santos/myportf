package br.com.myportf.config;

import java.io.IOException;
import java.nio.file.Files;
import java.time.Clock;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

	private final AppProperties props;

	public WebConfig(AppProperties props) {
		this.props = props;
	}

	@Bean
	static Clock relogio() {
		return Clock.systemUTC();
	}

	@Override
	public void addResourceHandlers(ResourceHandlerRegistry registry) {
		var diretorio = props.fotos().caminho();
		try {
			Files.createDirectories(diretorio);
		}
		catch (IOException e) {
			throw new IllegalStateException("Não foi possível criar o diretório de fotos " + diretorio, e);
		}
		// O nome do arquivo é aleatório e nunca reaproveitado, então o cache pode ser permanente.
		registry.addResourceHandler("/midia/**")
			.addResourceLocations(diretorio.toUri().toString())
			.setCacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable());
		registry.addResourceHandler("/assets/**")
			.addResourceLocations("classpath:/static/assets/")
			.setCacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable());
	}

}
