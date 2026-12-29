package br.com.myportf.integracao.meta;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/** App da plataforma na Meta. Existe no máximo uma linha. */
@Entity
public class ConfiguracaoMeta {

	static final Long ID = 1L;

	@Id
	private Long id = ID;

	private String appIdCifrado;

	private String appSecretCifrado;

	/** Configuração do Login do Facebook para Empresas; quando existe, substitui a lista de permissões. */
	private String configId;

	public Long getId() {
		return id;
	}

	public String getAppIdCifrado() {
		return appIdCifrado;
	}

	public void setAppIdCifrado(String appIdCifrado) {
		this.appIdCifrado = appIdCifrado;
	}

	public String getAppSecretCifrado() {
		return appSecretCifrado;
	}

	public void setAppSecretCifrado(String appSecretCifrado) {
		this.appSecretCifrado = appSecretCifrado;
	}

	public String getConfigId() {
		return configId;
	}

	public void setConfigId(String configId) {
		this.configId = configId;
	}
}
