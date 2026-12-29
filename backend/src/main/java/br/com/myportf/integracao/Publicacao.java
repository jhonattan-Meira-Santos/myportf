package br.com.myportf.integracao;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;

/**
 * Um anúncio em um canal. Também é o item da fila: proximaExecucao preenchida indica que o post
 * precisa ser conciliado com o estado atual do anúncio.
 */
@Entity
public class Publicacao {

	private static final int TAMANHO_ERRO = 500;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long corretorId;

	/** Nulo quando o anúncio foi excluído e falta remover o post. */
	private Long anuncioId;

	@Enumerated(EnumType.STRING)
	private Canal canal;

	private boolean vinculado;

	@Enumerated(EnumType.STRING)
	private Situacao situacao;

	/** Cópia do título, para identificar o post depois que o anúncio é excluído. */
	private String titulo;

	/** Página, conta ou catálogo onde foi publicado. */
	private String contaId;

	private String idExterno;

	private String link;

	private String erro;

	/** JSON do último conteúdo enviado, comparado para saber o que mudou. */
	@Column(columnDefinition = "MEDIUMTEXT")
	private String conteudo;

	/** JSON do progresso de uma publicação em várias chamadas. */
	@Column(columnDefinition = "TEXT")
	private String etapa;

	/** Aumenta a cada alteração, para o worker perceber edições feitas enquanto trabalhava. */
	private int revisao;

	private int tentativas;

	private Instant proximaExecucao;

	private Instant bloqueadoAte;

	private Instant sincronizadoEm;

	public void agendar(Instant quando) {
		this.revisao++;
		this.tentativas = 0;
		this.proximaExecucao = quando;
		this.situacao = Situacao.PENDENTE;
		this.erro = null;
	}

	public void falhar(Situacao situacao, String mensagem) {
		this.situacao = situacao;
		this.erro = mensagem.length() > TAMANHO_ERRO ? mensagem.substring(0, TAMANHO_ERRO) : mensagem;
		this.proximaExecucao = null;
	}

	/** O post não existe (mais) na rede. */
	public void esquecerPost() {
		this.idExterno = null;
		this.link = null;
		this.conteudo = null;
		this.etapa = null;
		this.contaId = null;
	}

	public Long getId() {
		return id;
	}

	public Long getCorretorId() {
		return corretorId;
	}

	public void setCorretorId(Long corretorId) {
		this.corretorId = corretorId;
	}

	public Long getAnuncioId() {
		return anuncioId;
	}

	public void setAnuncioId(Long anuncioId) {
		this.anuncioId = anuncioId;
	}

	public Canal getCanal() {
		return canal;
	}

	public void setCanal(Canal canal) {
		this.canal = canal;
	}

	public boolean isVinculado() {
		return vinculado;
	}

	public void setVinculado(boolean vinculado) {
		this.vinculado = vinculado;
	}

	public Situacao getSituacao() {
		return situacao;
	}

	public void setSituacao(Situacao situacao) {
		this.situacao = situacao;
	}

	public String getTitulo() {
		return titulo;
	}

	public void setTitulo(String titulo) {
		this.titulo = titulo;
	}

	public String getContaId() {
		return contaId;
	}

	public void setContaId(String contaId) {
		this.contaId = contaId;
	}

	public String getIdExterno() {
		return idExterno;
	}

	public void setIdExterno(String idExterno) {
		this.idExterno = idExterno;
	}

	public String getLink() {
		return link;
	}

	public void setLink(String link) {
		this.link = link;
	}

	public String getErro() {
		return erro;
	}

	public void setErro(String erro) {
		this.erro = erro;
	}

	public String getConteudo() {
		return conteudo;
	}

	public void setConteudo(String conteudo) {
		this.conteudo = conteudo;
	}

	public String getEtapa() {
		return etapa;
	}

	public void setEtapa(String etapa) {
		this.etapa = etapa;
	}

	public int getRevisao() {
		return revisao;
	}

	public void setRevisao(int revisao) {
		this.revisao = revisao;
	}

	public int getTentativas() {
		return tentativas;
	}

	public void setTentativas(int tentativas) {
		this.tentativas = tentativas;
	}

	public Instant getProximaExecucao() {
		return proximaExecucao;
	}

	public void setProximaExecucao(Instant proximaExecucao) {
		this.proximaExecucao = proximaExecucao;
	}

	public Instant getBloqueadoAte() {
		return bloqueadoAte;
	}

	public void setBloqueadoAte(Instant bloqueadoAte) {
		this.bloqueadoAte = bloqueadoAte;
	}

	public Instant getSincronizadoEm() {
		return sincronizadoEm;
	}

	public void setSincronizadoEm(Instant sincronizadoEm) {
		this.sincronizadoEm = sincronizadoEm;
	}
}
