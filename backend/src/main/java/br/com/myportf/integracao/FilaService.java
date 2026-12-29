package br.com.myportf.integracao;

import br.com.myportf.anuncio.Anuncio;
import br.com.myportf.anuncio.AnuncioFoto;
import br.com.myportf.anuncio.AnuncioFotoRepository;
import br.com.myportf.anuncio.AnuncioRepository;
import br.com.myportf.condominio.Comodidade;
import br.com.myportf.condominio.Condominio;
import br.com.myportf.condominio.CondominioRepository;
import br.com.myportf.config.AppProperties;
import br.com.myportf.corretor.CorretorRepository;
import br.com.myportf.integracao.meta.ConexaoMetaService;
import br.com.myportf.integracao.meta.MetaException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.function.Consumer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** Transações curtas em volta das chamadas à rede, que nunca acontecem com o banco travado. */
@Service
class FilaService {

	/** Se a aplicação cair no meio do trabalho, outro ciclo retoma depois deste prazo. */
	private static final Duration PRAZO_DE_TRABALHO = Duration.ofMinutes(15);

	private static final List<Duration> ESPERAS = List.of(Duration.ofMinutes(1), Duration.ofMinutes(5),
			Duration.ofMinutes(15), Duration.ofHours(1), Duration.ofHours(3), Duration.ofHours(6));

	private static final int MAXIMO_DE_ESPERAS = 30;

	/** desejado nulo = o post não deve existir. */
	record Trabalho(Long id, Long corretorId, Canal canal, int revisao, String contaId, String idExterno,
			Conteudo desejado, Conteudo publicado, Etapa etapa, Credenciais credenciais) {
	}

	private final PublicacaoRepository publicacoes;

	private final AnuncioRepository anuncios;

	private final AnuncioFotoRepository fotos;

	private final CondominioRepository condominios;

	private final CorretorRepository corretores;

	private final ConexaoMetaService conexoes;

	private final JsonMapper json;

	private final AppProperties props;

	private final Clock relogio;

	FilaService(PublicacaoRepository publicacoes, AnuncioRepository anuncios, AnuncioFotoRepository fotos,
			CondominioRepository condominios, CorretorRepository corretores, ConexaoMetaService conexoes, JsonMapper json,
			AppProperties props, Clock relogio) {
		this.publicacoes = publicacoes;
		this.anuncios = anuncios;
		this.fotos = fotos;
		this.condominios = condominios;
		this.corretores = corretores;
		this.conexoes = conexoes;
		this.json = json;
		this.props = props;
		this.relogio = relogio;
	}

	@Transactional
	public List<Long> reivindicar(int limite) {
		Instant agora = relogio.instant();
		List<Publicacao> vencidas = publicacoes.travarVencidas(agora, limite);
		vencidas.forEach(p -> p.setBloqueadoAte(agora.plus(PRAZO_DE_TRABALHO)));
		return vencidas.stream().map(Publicacao::getId).toList();
	}

	@Transactional(readOnly = true)
	public Trabalho carregar(Long id) {
		Publicacao p = publicacoes.findById(id).orElseThrow();
		Conteudo desejado = p.isVinculado() && p.getAnuncioId() != null
				? anuncios.findById(p.getAnuncioId()).filter(Anuncio::publicado).map(this::conteudo).orElse(null) : null;
		Etapa etapa = p.getEtapa() == null ? new Etapa() : json.readValue(p.getEtapa(), Etapa.class);
		Conteudo publicado = p.getConteudo() == null ? null : json.readValue(p.getConteudo(), Conteudo.class);
		return new Trabalho(id, p.getCorretorId(), p.getCanal(), p.getRevisao(), p.getContaId(), p.getIdExterno(),
				desejado, publicado, etapa, conexoes.credenciais(p.getCorretorId()));
	}

	@Transactional
	public void salvarEtapa(Long id, String contaId, Etapa etapa) {
		publicacoes.findWithLockById(id).ifPresent(p -> {
			p.setEtapa(json.writeValueAsString(etapa));
			p.setContaId(contaId);
		});
	}

	@Transactional
	public void publicado(Trabalho t, String contaId, CanalPublicacao.Post post) {
		concluir(t, p -> {
			p.setIdExterno(post.id());
			if (post.link() != null) {
				p.setLink(post.link());
			}
			p.setContaId(contaId);
			p.setConteudo(json.writeValueAsString(post.conteudo()));
			p.setEtapa(null);
			p.setTentativas(0);
			p.setSincronizadoEm(relogio.instant());
			if (p.getRevisao() != t.revisao()) {
				return;
			}
			boolean atual = post.conteudo().equals(t.desejado());
			p.setErro(null);
			p.setSituacao(atual ? Situacao.PUBLICADO : Situacao.PENDENTE);
			p.setProximaExecucao(atual ? null : relogio.instant());
		});
	}

	@Transactional
	public void removido(Trabalho t) {
		concluir(t, p -> {
			if (p.getAnuncioId() == null) {
				publicacoes.delete(p);
				return;
			}
			p.esquecerPost();
			p.setTentativas(0);
			if (p.getRevisao() == t.revisao()) {
				p.setErro(null);
				p.setProximaExecucao(null);
				p.setSituacao(p.isVinculado() ? Situacao.AGUARDANDO : Situacao.DESVINCULADO);
			}
		});
	}

	/** O post foi apagado direto na rede: só publica de novo se o corretor pedir. */
	@Transactional
	public void postSumiu(Trabalho t) {
		concluir(t, p -> {
			p.esquecerPost();
			p.falhar(Situacao.ERRO, "O post foi apagado na rede. Use \"Tentar novamente\" para publicar de novo.");
		});
	}

	@Transactional
	public void aguardar(Trabalho t, Etapa etapa, Duration espera) {
		concluir(t, p -> {
			etapa.esperas++;
			p.setEtapa(json.writeValueAsString(etapa));
			if (p.getRevisao() != t.revisao()) {
				return;
			}
			if (etapa.esperas > MAXIMO_DE_ESPERAS) {
				p.setEtapa(etapa.publicando ? p.getEtapa() : null);
				p.falhar(Situacao.ERRO, "A rede não terminou de processar a publicação. Tente novamente.");
			}
			else {
				p.setProximaExecucao(relogio.instant().plus(espera));
			}
		});
	}

	@Transactional
	public void falhou(Trabalho t, MetaException erro) {
		if (erro.tipo() == MetaException.Tipo.AUTORIZACAO) {
			conexoes.marcarParaReconectar(t.corretorId());
		}
		concluir(t, p -> {
			if (p.getRevisao() != t.revisao()) {
				return;
			}
			switch (erro.tipo()) {
				case AUTORIZACAO -> p.falhar(Situacao.RECONECTAR, erro.getMessage());
				case CONTEUDO -> p.falhar(Situacao.ERRO, erro.getMessage());
				case TEMPORARIO -> {
					int tentativa = p.getTentativas();
					if (tentativa >= ESPERAS.size()) {
						p.falhar(Situacao.ERRO, erro.getMessage());
					}
					else {
						p.setTentativas(tentativa + 1);
						p.setErro(erro.getMessage());
						p.setProximaExecucao(relogio.instant().plus(ESPERAS.get(tentativa)));
					}
				}
			}
		});
	}

	@Transactional
	public void parar(Trabalho t, Situacao situacao, String mensagem) {
		concluir(t, p -> {
			if (p.getRevisao() == t.revisao()) {
				p.falhar(situacao, mensagem);
			}
		});
	}

	/** Se a revisão mudou durante o trabalho, o novo agendamento feito pelo usuário é preservado. */
	private void concluir(Trabalho t, Consumer<Publicacao> alteracao) {
		publicacoes.findWithLockById(t.id()).ifPresent(p -> {
			p.setBloqueadoAte(null);
			alteracao.accept(p);
		});
	}

	private Conteudo conteudo(Anuncio a) {
		Condominio condominio = a.getCondominioId() == null ? null
				: condominios.findByIdAndCorretorId(a.getCondominioId(), a.getCorretorId()).orElse(null);
		String slug = corretores.findById(a.getCorretorId()).orElseThrow().getSlug();
		return new Conteudo(a.getTitulo(), a.getDescricao(), a.getFinalidade(), a.getTipoImovel(), a.getValor(),
				a.getValorCondominio(), a.getValorIptu(), a.getIptuPeriodicidade(), a.getBairro(), a.getCidade(),
				a.getUf(), a.getQuartos(), a.getBanheiros(), a.getVagas(), a.isDisponivel(),
				condominio == null ? null : condominio.getNome(),
				condominio == null ? List.of() : condominio.getComodidades().stream().map(Comodidade::getNome).toList(),
				fotos.findByAnuncioIdOrderByOrdemAscIdAsc(a.getId()).stream().map(AnuncioFoto::getArquivo).toList(),
				props.urlDoSubdominio(slug) + "/imovel/" + a.getId());
	}

}
