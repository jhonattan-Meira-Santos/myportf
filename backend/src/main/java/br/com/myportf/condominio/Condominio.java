package br.com.myportf.condominio;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OrderBy;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
public class Condominio {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long corretorId;

	private String nome;

	private String descricao;

	private String cep;

	private String logradouro;

	private String numero;

	private String bairro;

	private String cidade;

	private String uf;

	@ManyToMany
	@JoinTable(name = "condominio_comodidade", joinColumns = @JoinColumn(name = "condominio_id"),
			inverseJoinColumns = @JoinColumn(name = "comodidade_id"))
	@OrderBy("nome")
	private Set<Comodidade> comodidades = new LinkedHashSet<>();

	public Long getId() {
		return id;
	}

	public Long getCorretorId() {
		return corretorId;
	}

	public void setCorretorId(Long corretorId) {
		this.corretorId = corretorId;
	}

	public String getNome() {
		return nome;
	}

	public void setNome(String nome) {
		this.nome = nome;
	}

	public String getDescricao() {
		return descricao;
	}

	public void setDescricao(String descricao) {
		this.descricao = descricao;
	}

	public String getCep() {
		return cep;
	}

	public void setCep(String cep) {
		this.cep = cep;
	}

	public String getLogradouro() {
		return logradouro;
	}

	public void setLogradouro(String logradouro) {
		this.logradouro = logradouro;
	}

	public String getNumero() {
		return numero;
	}

	public void setNumero(String numero) {
		this.numero = numero;
	}

	public String getBairro() {
		return bairro;
	}

	public void setBairro(String bairro) {
		this.bairro = bairro;
	}

	public String getCidade() {
		return cidade;
	}

	public void setCidade(String cidade) {
		this.cidade = cidade;
	}

	public String getUf() {
		return uf;
	}

	public void setUf(String uf) {
		this.uf = uf;
	}

	public Set<Comodidade> getComodidades() {
		return comodidades;
	}

	public void setComodidades(Set<Comodidade> comodidades) {
		this.comodidades = comodidades;
	}
}
