package br.com.myportf.anuncio;

import br.com.myportf.anuncio.AnuncioDtos.Detalhe;
import br.com.myportf.anuncio.AnuncioDtos.FotoDto;
import br.com.myportf.anuncio.AnuncioDtos.ItemPainel;
import br.com.myportf.anuncio.AnuncioDtos.Pagina;
import br.com.myportf.anuncio.AnuncioDtos.Resumo;
import br.com.myportf.condominio.CondominioRepository;
import br.com.myportf.config.AppProperties;
import br.com.myportf.config.NaoEncontradoException;
import br.com.myportf.config.RegraException;
import br.com.myportf.corretor.CorretorRepository;
import br.com.myportf.foto.FotoArmazenamento;
import br.com.myportf.integracao.Canal;
import br.com.myportf.integracao.PublicacaoService;
import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Toda operação recebe o corretor da sessão e só enxerga os anúncios dele. */
@Service
public class AnuncioService {

	private static final int TAMANHO_PAGINA = 20;

	private final AnuncioRepository anuncios;

	private final AnuncioFotoRepository fotos;

	private final CondominioRepository condominios;

	private final CorretorRepository corretores;

	private final PublicacaoService publicacoes;

	private final FotoArmazenamento armazenamento;

	private final AppProperties props;

	private final Clock relogio;

	public AnuncioService(AnuncioRepository anuncios, AnuncioFotoRepository fotos, CondominioRepository condominios,
			CorretorRepository corretores, PublicacaoService publicacoes, FotoArmazenamento armazenamento,
			AppProperties props, Clock relogio) {
		this.anuncios = anuncios;
		this.fotos = fotos;
		this.condominios = condominios;
		this.corretores = corretores;
		this.publicacoes = publicacoes;
		this.armazenamento = armazenamento;
		this.props = props;
		this.relogio = relogio;
	}

	@Transactional(readOnly = true)
	public Pagina<ItemPainel> listar(Long corretorId, String busca, int pagina) {
		Page<Anuncio> resultado = anuncios.buscar(corretorId, busca.trim(), PageRequest.of(pagina, TAMANHO_PAGINA));
		List<Long> ids = resultado.map(Anuncio::getId).toList();
		Map<Long, AnuncioFoto> capas = capas(ids);
		var porAnuncio = publicacoes.porAnuncio(ids);
		List<ItemPainel> itens = resultado
			.map(a -> new ItemPainel(Resumo.de(a, capas.get(a.getId())), porAnuncio.getOrDefault(a.getId(), List.of())))
			.toList();
		return new Pagina<>(itens, pagina, resultado.getTotalPages(), resultado.getTotalElements());
	}

	@Transactional(readOnly = true)
	public Detalhe ver(Long corretorId, Long id) {
		return detalhe(buscar(corretorId, id));
	}

	@Transactional
	public Detalhe criar(Long corretorId, AnuncioRequest dados) {
		Anuncio anuncio = new Anuncio();
		anuncio.setCorretorId(corretorId);
		anuncio.setCriadoEm(relogio.instant());
		preencher(anuncio, dados);
		anuncios.save(anuncio);
		publicacoes.definirCanais(anuncio, dados.canais());
		return detalhe(anuncio);
	}

	@Transactional
	public Detalhe editar(Long corretorId, Long id, AnuncioRequest dados) {
		Anuncio anuncio = travar(corretorId, id);
		preencher(anuncio, dados);
		publicacoes.definirCanais(anuncio, dados.canais());
		publicacoes.agendarEdicao(id);
		return detalhe(anuncio);
	}

	@Transactional
	public Detalhe alterarDisponibilidade(Long corretorId, Long id, boolean disponivel) {
		Anuncio anuncio = travar(corretorId, id);
		anuncio.setDisponivel(disponivel);
		anuncio.setAtualizadoEm(relogio.instant());
		publicacoes.agendarEdicao(id);
		return detalhe(anuncio);
	}

	@Transactional
	public Detalhe publicar(Long corretorId, Long id) {
		Anuncio anuncio = travar(corretorId, id);
		if (fotos.countByAnuncioId(id) == 0) {
			throw new RegraException("Adicione pelo menos uma foto antes de publicar.");
		}
		if (!anuncio.publicado()) {
			anuncio.setStatus(StatusAnuncio.PUBLICADO);
			anuncio.setPublicadoEm(relogio.instant());
			publicacoes.agendarAgora(id);
		}
		return detalhe(anuncio);
	}

	/** Volta a rascunho: sai da vitrine e os posts são removidos das redes. */
	@Transactional
	public Detalhe despublicar(Long corretorId, Long id) {
		Anuncio anuncio = travar(corretorId, id);
		if (anuncio.publicado()) {
			anuncio.setStatus(StatusAnuncio.RASCUNHO);
			publicacoes.agendarAgora(id);
		}
		return detalhe(anuncio);
	}

	@Transactional
	public void excluir(Long corretorId, Long id) {
		Anuncio anuncio = travar(corretorId, id);
		List<AnuncioFoto> lista = fotos.findByAnuncioIdOrderByOrdemAscIdAsc(id);
		publicacoes.anuncioExcluido(id);
		fotos.deleteAllInBatch(lista);
		anuncios.delete(anuncio);
		armazenamento.apagarAposCommit(lista.stream().map(AnuncioFoto::getArquivo).toList());
	}

	/** Verificação barata antes de processar a imagem; o limite definitivo é conferido com trava. */
	@Transactional(readOnly = true)
	public void conferirEspaco(Long corretorId, Long id) {
		buscar(corretorId, id);
		conferirLimite(id);
	}

	@Transactional
	public FotoDto adicionarFoto(Long corretorId, Long id, FotoArmazenamento.Foto salva) {
		armazenamento.apagarSeDesfizer(salva.arquivo());
		travar(corretorId, id);
		conferirLimite(id);
		AnuncioFoto foto = new AnuncioFoto();
		foto.setAnuncioId(id);
		foto.setArquivo(salva.arquivo());
		foto.setLargura(salva.largura());
		foto.setAltura(salva.altura());
		foto.setOrdem(fotos.maiorOrdem(id) + 1);
		fotos.save(foto);
		publicacoes.agendarEdicao(id);
		return FotoDto.de(foto);
	}

	@Transactional
	public void removerFoto(Long corretorId, Long id, Long fotoId) {
		Anuncio anuncio = travar(corretorId, id);
		AnuncioFoto foto = fotos.findById(fotoId)
			.filter(f -> f.getAnuncioId().equals(id))
			.orElseThrow(() -> new NaoEncontradoException("Foto não encontrada."));
		if (anuncio.publicado() && fotos.countByAnuncioId(id) == 1) {
			throw new RegraException("Um anúncio publicado precisa de pelo menos uma foto.");
		}
		fotos.delete(foto);
		armazenamento.apagarAposCommit(List.of(foto.getArquivo()));
		publicacoes.agendarEdicao(id);
	}

	@Transactional
	public List<FotoDto> ordenarFotos(Long corretorId, Long id, List<Long> ordem) {
		travar(corretorId, id);
		Map<Long, AnuncioFoto> porId = fotos.findByAnuncioIdOrderByOrdemAscIdAsc(id)
			.stream()
			.collect(Collectors.toMap(AnuncioFoto::getId, Function.identity()));
		if (ordem.size() != porId.size() || !new HashSet<>(ordem).equals(porId.keySet())) {
			throw new RegraException("As fotos mudaram enquanto você ordenava. Recarregue a página.");
		}
		for (int i = 0; i < ordem.size(); i++) {
			porId.get(ordem.get(i)).setOrdem(i);
		}
		publicacoes.agendarEdicao(id);
		return ordem.stream().map(porId::get).map(FotoDto::de).toList();
	}

	@Transactional
	public Detalhe tentarNovamente(Long corretorId, Long id, Canal canal) {
		Anuncio anuncio = buscar(corretorId, id);
		publicacoes.tentarNovamente(id, canal);
		return detalhe(anuncio);
	}

	public Map<Long, AnuncioFoto> capas(List<Long> ids) {
		return ids.isEmpty() ? Map.of()
				: fotos.capas(ids).stream().collect(Collectors.toMap(AnuncioFoto::getAnuncioId, Function.identity(), (a, b) -> a));
	}

	private void conferirLimite(Long id) {
		int maximo = props.fotos().maximoPorAnuncio();
		if (fotos.countByAnuncioId(id) >= maximo) {
			throw new RegraException("O anúncio já tem o máximo de " + maximo + " fotos.");
		}
	}

	private Anuncio buscar(Long corretorId, Long id) {
		return anuncios.findByIdAndCorretorId(id, corretorId).orElseThrow(AnuncioService::naoEncontrado);
	}

	private Anuncio travar(Long corretorId, Long id) {
		return anuncios.findWithLockByIdAndCorretorId(id, corretorId).orElseThrow(AnuncioService::naoEncontrado);
	}

	private static NaoEncontradoException naoEncontrado() {
		return new NaoEncontradoException("Anúncio não encontrado.");
	}

	private void preencher(Anuncio a, AnuncioRequest d) {
		if (d.valorIptu() != null && d.iptuPeriodicidade() == null) {
			throw new RegraException("iptuPeriodicidade", "Informe se o IPTU é mensal ou anual");
		}
		if (d.condominioId() != null && !condominios.existsByIdAndCorretorId(d.condominioId(), a.getCorretorId())) {
			throw new RegraException("condominioId", "Condomínio não encontrado");
		}
		a.setTitulo(d.titulo().trim());
		a.setDescricao(d.descricao().trim());
		a.setFinalidade(d.finalidade());
		a.setTipoImovel(d.tipoImovel());
		a.setValor(d.valor());
		a.setValorCondominio(d.valorCondominio());
		a.setValorIptu(d.valorIptu());
		a.setIptuPeriodicidade(d.valorIptu() == null ? null : d.iptuPeriodicidade());
		a.setCep(d.cep());
		a.setLogradouro(d.logradouro().trim());
		a.setNumero(d.numero());
		a.setComplemento(d.complemento());
		a.setBairro(d.bairro().trim());
		a.setCidade(d.cidade().trim());
		a.setUf(d.uf());
		a.setQuartos(d.quartos());
		a.setBanheiros(d.banheiros());
		a.setVagas(d.vagas());
		a.setDisponivel(d.disponivel());
		a.setCondominioId(d.condominioId());
		a.setAtualizadoEm(relogio.instant());
	}

	private Detalhe detalhe(Anuncio a) {
		String slug = corretores.findById(a.getCorretorId()).orElseThrow().getSlug();
		return new Detalhe(a.getId(), a.getTitulo(), a.getDescricao(), a.getFinalidade(), a.getTipoImovel(),
				a.getValor(), a.getValorCondominio(), a.getValorIptu(), a.getIptuPeriodicidade(), a.getCep(),
				a.getLogradouro(), a.getNumero(), a.getComplemento(), a.getBairro(), a.getCidade(), a.getUf(),
				a.getQuartos(), a.getBanheiros(), a.getVagas(), a.isDisponivel(), a.getCondominioId(), a.getStatus(),
				props.urlDoSubdominio(slug) + "/imovel/" + a.getId(),
				fotos.findByAnuncioIdOrderByOrdemAscIdAsc(a.getId()).stream().map(FotoDto::de).toList(),
				publicacoes.porAnuncio(List.of(a.getId())).getOrDefault(a.getId(), List.of()));
	}

}
