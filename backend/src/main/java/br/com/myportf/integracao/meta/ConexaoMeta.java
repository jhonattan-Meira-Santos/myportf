package br.com.myportf.integracao.meta;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.time.Instant;

@Entity
public class ConexaoMeta {

	@Id
	private Long corretorId;

	@Column(columnDefinition = "TEXT")
	private String tokenUsuarioCifrado;

	/** Vale para o token do usuário, usado no catálogo. O token da Página não tem data de validade. */
	private Instant tokenExpiraEm;

	@Column(columnDefinition = "TEXT")
	private String tokenPaginaCifrado;

	private String paginaId;

	private String paginaNome;

	private String instagramId;

	private String instagramUsuario;

	private String catalogoId;

	private String catalogoNome;

	private boolean reconectar;

	private Instant conectadoEm;

	public Long getCorretorId() {
		return corretorId;
	}

	public void setCorretorId(Long corretorId) {
		this.corretorId = corretorId;
	}

	public String getTokenUsuarioCifrado() {
		return tokenUsuarioCifrado;
	}

	public void setTokenUsuarioCifrado(String tokenUsuarioCifrado) {
		this.tokenUsuarioCifrado = tokenUsuarioCifrado;
	}

	public Instant getTokenExpiraEm() {
		return tokenExpiraEm;
	}

	public void setTokenExpiraEm(Instant tokenExpiraEm) {
		this.tokenExpiraEm = tokenExpiraEm;
	}

	public String getTokenPaginaCifrado() {
		return tokenPaginaCifrado;
	}

	public void setTokenPaginaCifrado(String tokenPaginaCifrado) {
		this.tokenPaginaCifrado = tokenPaginaCifrado;
	}

	public String getPaginaId() {
		return paginaId;
	}

	public void setPaginaId(String paginaId) {
		this.paginaId = paginaId;
	}

	public String getPaginaNome() {
		return paginaNome;
	}

	public void setPaginaNome(String paginaNome) {
		this.paginaNome = paginaNome;
	}

	public String getInstagramId() {
		return instagramId;
	}

	public void setInstagramId(String instagramId) {
		this.instagramId = instagramId;
	}

	public String getInstagramUsuario() {
		return instagramUsuario;
	}

	public void setInstagramUsuario(String instagramUsuario) {
		this.instagramUsuario = instagramUsuario;
	}

	public String getCatalogoId() {
		return catalogoId;
	}

	public void setCatalogoId(String catalogoId) {
		this.catalogoId = catalogoId;
	}

	public String getCatalogoNome() {
		return catalogoNome;
	}

	public void setCatalogoNome(String catalogoNome) {
		this.catalogoNome = catalogoNome;
	}

	public boolean isReconectar() {
		return reconectar;
	}

	public void setReconectar(boolean reconectar) {
		this.reconectar = reconectar;
	}

	public Instant getConectadoEm() {
		return conectadoEm;
	}

	public void setConectadoEm(Instant conectadoEm) {
		this.conectadoEm = conectadoEm;
	}
}
