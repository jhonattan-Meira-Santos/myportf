package br.com.myportf.cripto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.myportf.config.AppProperties;
import java.util.Arrays;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class CriptoServiceTest {

	private static final String CHAVE_1 = chave(1);

	private static final String CHAVE_2 = chave(2);

	@Test
	void cifraDeFormaDiferenteACadaVezERecuperaOTexto() {
		var cripto = cripto("1:" + CHAVE_1);
		String a = cripto.cifrar("token-secreto", "ctx");
		String b = cripto.cifrar("token-secreto", "ctx");
		assertThat(a).isNotEqualTo(b).doesNotContain("token-secreto");
		assertThat(cripto.decifrar(a, "ctx")).isEqualTo("token-secreto");
	}

	@Test
	void naoDecifraEmOutroContexto() {
		var cripto = cripto("1:" + CHAVE_1);
		String valor = cripto.cifrar("token", "conexao_meta:1:token_pagina");
		assertThatThrownBy(() -> cripto.decifrar(valor, "conexao_meta:2:token_pagina"))
			.isInstanceOf(IllegalStateException.class);
	}

	@Test
	void trocaDeChaveMantemOsValoresAntigosLegiveis() {
		String antigo = cripto("1:" + CHAVE_1).cifrar("token", "ctx");
		var novo = cripto("2:" + CHAVE_2 + ",1:" + CHAVE_1);
		assertThat(novo.decifrar(antigo, "ctx")).isEqualTo("token");
		assertThat(novo.cifrar("token", "ctx")).startsWith("2:");
	}

	@Test
	void recusaChaveAusenteOuCurta() {
		assertThatThrownBy(() -> cripto("")).hasMessageContaining("APP_CRYPTO_KEY");
		assertThatThrownBy(() -> cripto("1:abc")).hasMessageContaining("APP_CRYPTO_KEY");
	}

	private static CriptoService cripto(String chaves) {
		return new CriptoService(
				new AppProperties("http", "localhost", "", "", false, "", "", chaves, null, null, null));
	}

	private static String chave(int valor) {
		byte[] bytes = new byte[32];
		Arrays.fill(bytes, (byte) valor);
		return Base64.getEncoder().encodeToString(bytes);
	}

}
