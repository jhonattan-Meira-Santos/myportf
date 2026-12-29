package br.com.myportf.integracao.meta;

import br.com.myportf.config.RegraException;
import br.com.myportf.cripto.CriptoService;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class ConfiguracaoMetaService {

	private static final String CONTEXTO_ID = "configuracao_meta:app_id";

	private static final String CONTEXTO_SECRET = "configuracao_meta:app_secret";

	record App(String id, String secret, String configId) {

		@Override
		public String toString() {
			return "App[oculto]";
		}

	}

	private final ConfiguracaoMetaRepository configuracoes;

	private final CriptoService cripto;

	ConfiguracaoMetaService(ConfiguracaoMetaRepository configuracoes, CriptoService cripto) {
		this.configuracoes = configuracoes;
		this.cripto = cripto;
	}

	@Transactional(readOnly = true)
	public Optional<App> app() {
		return configuracoes.findById(ConfiguracaoMeta.ID)
			.map(c -> new App(cripto.decifrar(c.getAppIdCifrado(), CONTEXTO_ID),
					cripto.decifrar(c.getAppSecretCifrado(), CONTEXTO_SECRET), c.getConfigId()));
	}

	/** Secret vazio mantém o atual, já que ele nunca é devolvido à tela. */
	@Transactional
	public void salvar(String appId, String secret, String configId) {
		ConfiguracaoMeta c = configuracoes.findById(ConfiguracaoMeta.ID).orElseGet(ConfiguracaoMeta::new);
		boolean semSecret = secret == null || secret.isBlank();
		if (semSecret && c.getAppSecretCifrado() == null) {
			throw new RegraException("appSecret", "Informe a chave secreta do app");
		}
		c.setAppIdCifrado(cripto.cifrar(appId.trim(), CONTEXTO_ID));
		if (!semSecret) {
			c.setAppSecretCifrado(cripto.cifrar(secret.trim(), CONTEXTO_SECRET));
		}
		c.setConfigId(configId == null || configId.isBlank() ? null : configId.trim());
		configuracoes.save(c);
	}

}
