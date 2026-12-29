package br.com.myportf.seguranca;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;

@Entity
public class Usuario {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private String nome;

	private String email;

	/** Nulo até o convite ser aceito. */
	private String senhaHash;

	@Enumerated(EnumType.STRING)
	private Papel papel;

	private boolean ativo = true;

	/** Muda a cada troca de senha, derrubando as sessões abertas. */
	private int versaoSenha;

	private Instant criadoEm;

	public void trocarSenha(String novoHash) {
		this.senhaHash = novoHash;
		this.versaoSenha++;
	}

	public Long getId() {
		return id;
	}

	public String getNome() {
		return nome;
	}

	public void setNome(String nome) {
		this.nome = nome;
	}

	public String getEmail() {
		return email;
	}

	public void setEmail(String email) {
		this.email = email;
	}

	public String getSenhaHash() {
		return senhaHash;
	}

	public void setSenhaHash(String senhaHash) {
		this.senhaHash = senhaHash;
	}

	public Papel getPapel() {
		return papel;
	}

	public void setPapel(Papel papel) {
		this.papel = papel;
	}

	public boolean isAtivo() {
		return ativo;
	}

	public void setAtivo(boolean ativo) {
		this.ativo = ativo;
	}

	public int getVersaoSenha() {
		return versaoSenha;
	}

	public void setVersaoSenha(int versaoSenha) {
		this.versaoSenha = versaoSenha;
	}

	public Instant getCriadoEm() {
		return criadoEm;
	}

	public void setCriadoEm(Instant criadoEm) {
		this.criadoEm = criadoEm;
	}
}
