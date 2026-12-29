package br.com.myportf.integracao.meta;

import br.com.myportf.config.AppProperties;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Chamadas à Graph API. O token vai no cabeçalho, nunca na URL, e os erros não o reproduzem. */
@Component
class MetaCliente {

	private final RestClient http;

	private final JsonMapper json;

	private final String base;

	MetaCliente(AppProperties props, JsonMapper json) {
		var fabrica = new JdkClientHttpRequestFactory(
				HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
		fabrica.setReadTimeout(Duration.ofSeconds(60));
		this.http = RestClient.builder().requestFactory(fabrica).build();
		this.json = json;
		this.base = props.meta().graphUrl() + "/" + props.meta().versao() + "/";
	}

	JsonNode get(String caminho, String token, Map<String, String> parametros) {
		return chamar(HttpMethod.GET, caminho + (parametros.isEmpty() ? "" : "?" + codificar(parametros)), token, null);
	}

	JsonNode post(String caminho, String token, Map<String, String> parametros) {
		return chamar(HttpMethod.POST, caminho, token, codificar(parametros));
	}

	JsonNode delete(String caminho, String token) {
		return chamar(HttpMethod.DELETE, caminho, token, null);
	}

	private JsonNode chamar(HttpMethod metodo, String caminho, String token, String corpo) {
		try {
			var pedido = http.method(metodo).uri(URI.create(base + caminho));
			if (token != null) {
				pedido.headers(h -> h.setBearerAuth(token));
			}
			if (corpo != null) {
				pedido.contentType(MediaType.APPLICATION_FORM_URLENCODED).body(corpo);
			}
			return pedido.exchange((req, resposta) -> {
				int status = resposta.getStatusCode().value();
				JsonNode conteudo = ler(resposta.getBody().readAllBytes());
				JsonNode erro = conteudo.path("error");
				if (status >= 400 || erro.isObject()) {
					String mensagem = erro.path("error_user_msg").asString("");
					throw MetaException.daResposta(status, erro.path("code").asInt(0), erro.path("error_subcode").asInt(0),
							erro.path("is_transient").asBoolean(false),
							mensagem.isEmpty() ? erro.path("message").asString("erro HTTP " + status) : mensagem);
				}
				return conteudo;
			});
		}
		catch (ResourceAccessException e) {
			throw MetaException.semResposta();
		}
	}

	private JsonNode ler(byte[] corpo) {
		try {
			return corpo.length == 0 ? json.createObjectNode() : json.readTree(corpo);
		}
		catch (JacksonException e) {
			return json.createObjectNode();
		}
	}

	private static String codificar(Map<String, String> parametros) {
		return parametros.entrySet()
			.stream()
			.map(p -> URLEncoder.encode(p.getKey(), StandardCharsets.UTF_8) + "="
					+ URLEncoder.encode(p.getValue(), StandardCharsets.UTF_8))
			.collect(Collectors.joining("&"));
	}

}
