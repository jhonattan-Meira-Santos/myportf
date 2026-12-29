package br.com.myportf.cripto;

import br.com.myportf.config.AppProperties;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Service;

/**
 * AES-256-GCM. O contexto (ex.: "conexao:12:token_pagina") é autenticado junto com o dado:
 * um valor copiado para outra linha ou coluna do banco não pode ser decifrado.
 */
@Service
public class CriptoService {

	private static final int TAMANHO_IV = 12;

	private static final int BITS_TAG = 128;

	private final Map<String, SecretKey> chaves = new LinkedHashMap<>();

	private final String versaoAtiva;

	private final SecureRandom aleatorio = new SecureRandom();

	public CriptoService(AppProperties props) {
		String configuracao = props.cryptoKey() == null ? "" : props.cryptoKey().trim();
		for (String item : configuracao.split(",")) {
			String[] partes = item.trim().split(":", 2);
			byte[] chave = partes.length == 2 ? decodificar(partes[1]) : new byte[0];
			if (chave.length != 32 || !partes[0].matches("\\d+")) {
				throw new IllegalStateException(
						"APP_CRYPTO_KEY inválida. Use o formato versao:chave, com a chave gerada por: openssl rand -base64 32");
			}
			chaves.put(partes[0], new SecretKeySpec(chave, "AES"));
		}
		versaoAtiva = chaves.keySet().iterator().next();
	}

	public String cifrar(String texto, String contexto) {
		byte[] iv = new byte[TAMANHO_IV];
		aleatorio.nextBytes(iv);
		byte[] cifrado = executar(Cipher.ENCRYPT_MODE, chaves.get(versaoAtiva), iv, contexto,
				texto.getBytes(StandardCharsets.UTF_8));
		byte[] tudo = ByteBuffer.allocate(iv.length + cifrado.length).put(iv).put(cifrado).array();
		return versaoAtiva + ":" + Base64.getEncoder().encodeToString(tudo);
	}

	public String decifrar(String valor, String contexto) {
		String[] partes = valor.split(":", 2);
		SecretKey chave = chaves.get(partes[0]);
		if (chave == null) {
			throw new IllegalStateException("Chave de criptografia versão " + partes[0] + " não está configurada");
		}
		ByteBuffer dados = ByteBuffer.wrap(Base64.getDecoder().decode(partes[1]));
		byte[] iv = new byte[TAMANHO_IV];
		dados.get(iv);
		byte[] cifrado = new byte[dados.remaining()];
		dados.get(cifrado);
		return new String(executar(Cipher.DECRYPT_MODE, chave, iv, contexto, cifrado), StandardCharsets.UTF_8);
	}

	private static byte[] executar(int modo, SecretKey chave, byte[] iv, String contexto, byte[] dados) {
		try {
			Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
			cipher.init(modo, chave, new GCMParameterSpec(BITS_TAG, iv));
			cipher.updateAAD(contexto.getBytes(StandardCharsets.UTF_8));
			return cipher.doFinal(dados);
		}
		catch (GeneralSecurityException e) {
			throw new IllegalStateException("Falha ao processar credencial criptografada", e);
		}
	}

	private static byte[] decodificar(String base64) {
		try {
			return Base64.getDecoder().decode(base64.trim());
		}
		catch (IllegalArgumentException e) {
			return new byte[0];
		}
	}

}
