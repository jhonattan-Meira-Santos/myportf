package br.com.myportf.integracao;

import br.com.myportf.anuncio.Anuncio;
import br.com.myportf.anuncio.AnuncioRepository;
import br.com.myportf.config.AppProperties;
import br.com.myportf.config.NaoEncontradoException;
import br.com.myportf.config.RegraException;
import br.com.myportf.integracao.meta.ConexaoMeta;
import br.com.myportf.integracao.meta.ConexaoMetaRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Registra o que precisa ser sincronizado, na mesma transação que altera o anúncio. */
@Service
public class PublicacaoService {

	private final PublicacaoRepository publicacoes;

	private final AnuncioRepository anuncios;

	private final ConexaoMetaRepository conexoes;

	private final AppProperties props;

	private final Clock relogio;

	public PublicacaoService(PublicacaoRepository publicacoes, AnuncioRepository anuncios,
			ConexaoMetaRepository conexoes, AppProperties props, Clock relogio) {
		this.publicacoes = publicacoes;
		this.anuncios = anuncios;
		this.conexoes = conexoes;
		this.props = props;
		this.relogio = relogio;
	}

	@Transactional(readOnly = true)
	public Map<Long, List<PublicacaoDto>> porAnuncio(Collection<Long> anuncioIds) {
		return anuncioIds.isEmpty() ? Map.of()
				: publicacoes.findByAnuncioIdInOrderByCanal(anuncioIds)
					.stream()
					.collect(Collectors.groupingBy(Publicacao::getAnuncioId,
							Collectors.mapping(PublicacaoDto::de, Collectors.toList())));
	}

	@Transactional
	public void definirCanais(Anuncio anuncio, Set<Canal> escolhidos) {
		if (escolhidos.contains(Canal.WHATSAPP) && anuncio.getValor() == null) {
			throw new RegraException("canais", "O catálogo do WhatsApp exige um valor. Preencha o valor ou desmarque o canal.");
		}
		Map<Canal, Publicacao> atuais = publicacoes.findWithLockByAnuncioId(anuncio.getId())
			.stream()
			.collect(Collectors.toMap(Publicacao::getCanal, Function.identity()));
		for (Canal canal : Canal.values()) {
			Publicacao p = atuais.get(canal);
			boolean vincular = escolhidos.contains(canal);
			if (p != null) {
				p.setTitulo(anuncio.getTitulo());
			}
			if (vincular && (p == null || !p.isVinculado())) {
				exigirConta(anuncio.getCorretorId(), canal);
				vincular(anuncio, canal, p == null ? new Publicacao() : p);
			}
			else if (!vincular && p != null && p.isVinculado()) {
				p.setVinculado(false);
				if (p.getIdExterno() != null || p.getEtapa() != null || p.getBloqueadoAte() != null) {
					p.agendar(relogio.instant());
				}
				else {
					p.setProximaExecucao(null);
					p.setErro(null);
					p.setSituacao(Situacao.DESVINCULADO);
				}
			}
		}
	}

	/** Espera um pouco antes de sincronizar, para juntar edições seguidas em uma só. */
	@Transactional
	public void agendarEdicao(Long anuncioId) {
		if (!anuncios.findById(anuncioId).map(Anuncio::publicado).orElse(false)) {
			return;
		}
		Instant agora = relogio.instant();
		for (Publicacao p : publicacoes.findWithLockByAnuncioId(anuncioId)) {
			if (p.isVinculado()) {
				p.agendar(agora.plus(
						p.getIdExterno() == null ? props.sync().atrasoPublicacao() : props.sync().atrasoEdicao()));
			}
		}
	}

	/** Publicar ou despublicar o anúncio vale imediatamente. */
	@Transactional
	public void agendarAgora(Long anuncioId) {
		Instant quando = relogio.instant().plus(props.sync().atrasoPublicacao());
		publicacoes.findWithLockByAnuncioId(anuncioId)
			.stream()
			.filter(p -> p.isVinculado() || p.getIdExterno() != null)
			.forEach(p -> p.agendar(quando));
	}

	/** Desliga as publicações do anúncio, mantendo as que ainda têm post a remover. */
	@Transactional
	public void anuncioExcluido(Long anuncioId) {
		for (Publicacao p : publicacoes.findWithLockByAnuncioId(anuncioId)) {
			if (p.getIdExterno() == null && p.getEtapa() == null && p.getBloqueadoAte() == null) {
				publicacoes.delete(p);
			}
			else {
				p.setAnuncioId(null);
				p.setVinculado(false);
				p.agendar(relogio.instant());
			}
		}
		publicacoes.flush();
	}

	@Transactional
	public void tentarNovamente(Long anuncioId, Canal canal) {
		publicacoes.findWithLockByAnuncioId(anuncioId)
			.stream()
			.filter(p -> p.getCanal() == canal)
			.findFirst()
			.orElseThrow(() -> new NaoEncontradoException("Publicação não encontrada."))
			.agendar(relogio.instant());
	}

	@Transactional(readOnly = true)
	public List<PublicacaoDto> remocoesPendentes(Long corretorId) {
		return publicacoes.findByCorretorIdAndAnuncioIdIsNullOrderById(corretorId)
			.stream()
			.map(PublicacaoDto::de)
			.toList();
	}

	@Transactional
	public void tentarRemocao(Long corretorId, Long id) {
		remocao(corretorId, id).agendar(relogio.instant());
	}

	/** O corretor já apagou o post pela própria rede. */
	@Transactional
	public void descartarRemocao(Long corretorId, Long id) {
		publicacoes.delete(remocao(corretorId, id));
	}

	/** Depois de reconectar a conta, retoma o que parou por falta de autorização. */
	@Transactional
	public void retomarAposConexao(Long corretorId) {
		publicacoes.findWithLockByCorretorIdAndSituacao(corretorId, Situacao.RECONECTAR)
			.forEach(p -> p.agendar(relogio.instant()));
	}

	private Publicacao remocao(Long corretorId, Long id) {
		return publicacoes.findWithLockByIdAndCorretorIdAndAnuncioIdIsNull(id, corretorId)
			.orElseThrow(() -> new NaoEncontradoException("Remoção não encontrada."));
	}

	private void vincular(Anuncio anuncio, Canal canal, Publicacao p) {
		p.setCorretorId(anuncio.getCorretorId());
		p.setAnuncioId(anuncio.getId());
		p.setCanal(canal);
		p.setTitulo(anuncio.getTitulo());
		p.setVinculado(true);
		p.setErro(null);
		if (anuncio.publicado()) {
			p.agendar(relogio.instant().plus(props.sync().atrasoPublicacao()));
		}
		else if (p.getProximaExecucao() == null) {
			p.setSituacao(Situacao.AGUARDANDO);
		}
		publicacoes.save(p);
	}

	private void exigirConta(Long corretorId, Canal canal) {
		boolean configurado = conexoes.findById(corretorId).map(c -> contaDe(c, canal) != null).orElse(false);
		if (!configurado) {
			throw new RegraException("canais", "Conecte sua conta em Integrações para usar: " + canal.rotulo() + ".");
		}
	}

	private static String contaDe(ConexaoMeta c, Canal canal) {
		return switch (canal) {
			case INSTAGRAM -> c.getInstagramId();
			case FACEBOOK -> c.getPaginaId();
			case WHATSAPP -> c.getCatalogoId();
		};
	}

}
