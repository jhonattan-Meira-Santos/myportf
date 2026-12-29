package br.com.myportf.vitrine;

import br.com.myportf.anuncio.Anuncio;
import br.com.myportf.anuncio.AnuncioDtos.FotoDto;
import br.com.myportf.anuncio.AnuncioDtos.Pagina;
import br.com.myportf.anuncio.AnuncioDtos.Resumo;
import br.com.myportf.anuncio.AnuncioFotoRepository;
import br.com.myportf.anuncio.AnuncioRepository;
import br.com.myportf.anuncio.AnuncioService;
import br.com.myportf.anuncio.Finalidade;
import br.com.myportf.anuncio.Periodicidade;
import br.com.myportf.anuncio.StatusAnuncio;
import br.com.myportf.anuncio.TipoImovel;
import br.com.myportf.condominio.Comodidade;
import br.com.myportf.condominio.CondominioRepository;
import br.com.myportf.config.NaoEncontradoException;
import br.com.myportf.corretor.Corretor;
import br.com.myportf.corretor.CorretorRepository;
import br.com.myportf.foto.FotoArmazenamento;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Dados públicos: só anúncios publicados do corretor dono do subdomínio. */
@Service
@Transactional(readOnly = true)
public class VitrineService {

	private static final int TAMANHO_PAGINA = 12;

	record Opcao(String valor, String rotulo) {
	}

	record Vitrine(String nome, String creci, String whatsapp, String bio, String foto, List<String> cidades,
			List<Opcao> tipos) {
	}

	record Filtro(Finalidade finalidade, TipoImovel tipo, String cidade, Integer quartos, BigDecimal minimo,
			BigDecimal maximo, Boolean soDisponiveis, Integer pagina) {
	}

	record CondominioPublico(String nome, String descricao, List<String> comodidades) {
	}

	record Imovel(Resumo resumo, String descricao, BigDecimal valorCondominio, BigDecimal valorIptu,
			Periodicidade iptuPeriodicidade, String cep, String logradouro, String numero, String complemento,
			CondominioPublico condominio, List<FotoDto> fotos) {
	}

	private final CorretorRepository corretores;

	private final AnuncioRepository anuncios;

	private final AnuncioFotoRepository fotos;

	private final CondominioRepository condominios;

	private final AnuncioService servicoAnuncio;

	VitrineService(CorretorRepository corretores, AnuncioRepository anuncios, AnuncioFotoRepository fotos,
			CondominioRepository condominios, AnuncioService servicoAnuncio) {
		this.corretores = corretores;
		this.anuncios = anuncios;
		this.fotos = fotos;
		this.condominios = condominios;
		this.servicoAnuncio = servicoAnuncio;
	}

	Vitrine vitrine(String slug) {
		Corretor c = corretor(slug);
		List<Opcao> tipos = anuncios.tiposPublicados(c.getId())
			.stream()
			.map(t -> new Opcao(t.name(), t.rotulo()))
			.sorted(Comparator.comparing(Opcao::rotulo))
			.toList();
		return new Vitrine(c.getNomeExibicao(), c.getCreci(), c.getWhatsapp(), c.getBio(),
				c.getFoto() == null ? null : "/midia/" + FotoArmazenamento.miniatura(c.getFoto()),
				anuncios.cidadesPublicadas(c.getId()), tipos);
	}

	Pagina<Resumo> buscar(String slug, Filtro f) {
		Long corretorId = corretor(slug).getId();
		int pagina = f.pagina() == null ? 0 : Math.max(0, f.pagina());
		Page<Anuncio> resultado = anuncios.findAll(filtro(corretorId, f), PageRequest.of(pagina, TAMANHO_PAGINA,
				Sort.by(Sort.Order.desc("disponivel"), Sort.Order.desc("publicadoEm"), Sort.Order.desc("id"))));
		var capas = servicoAnuncio.capas(resultado.map(Anuncio::getId).toList());
		return new Pagina<>(resultado.map(a -> Resumo.de(a, capas.get(a.getId()))).toList(), pagina,
				resultado.getTotalPages(), resultado.getTotalElements());
	}

	Imovel imovel(String slug, Long id) {
		Anuncio a = anuncios.findByIdAndCorretorIdAndStatus(id, corretor(slug).getId(), StatusAnuncio.PUBLICADO)
			.orElseThrow(() -> new NaoEncontradoException("Imóvel não encontrado."));
		CondominioPublico condominio = a.getCondominioId() == null ? null
				: condominios.findByIdAndCorretorId(a.getCondominioId(), a.getCorretorId())
					.map(c -> new CondominioPublico(c.getNome(), c.getDescricao(),
							c.getComodidades().stream().map(Comodidade::getNome).toList()))
					.orElse(null);
		var lista = fotos.findByAnuncioIdOrderByOrdemAscIdAsc(id);
		return new Imovel(Resumo.de(a, lista.isEmpty() ? null : lista.getFirst()), a.getDescricao(),
				a.getValorCondominio(), a.getValorIptu(), a.getIptuPeriodicidade(), a.getCep(), a.getLogradouro(),
				a.getNumero(), a.getComplemento(), condominio, lista.stream().map(FotoDto::de).toList());
	}

	private Corretor corretor(String slug) {
		return corretores.findBySlugAndAtivoTrue(slug)
			.orElseThrow(() -> new NaoEncontradoException("Vitrine não encontrada."));
	}

	private static Specification<Anuncio> filtro(Long corretorId, Filtro f) {
		return (a, consulta, cb) -> {
			List<Predicate> regras = new ArrayList<>();
			regras.add(cb.equal(a.get("corretorId"), corretorId));
			regras.add(cb.equal(a.get("status"), StatusAnuncio.PUBLICADO));
			if (f.finalidade() != null) {
				regras.add(cb.equal(a.get("finalidade"), f.finalidade()));
			}
			if (f.tipo() != null) {
				regras.add(cb.equal(a.get("tipoImovel"), f.tipo()));
			}
			if (f.cidade() != null && !f.cidade().isBlank()) {
				regras.add(cb.equal(a.get("cidade"), f.cidade()));
			}
			if (f.quartos() != null) {
				regras.add(cb.greaterThanOrEqualTo(a.get("quartos"), f.quartos()));
			}
			if (f.minimo() != null) {
				regras.add(cb.greaterThanOrEqualTo(a.get("valor"), f.minimo()));
			}
			if (f.maximo() != null) {
				regras.add(cb.lessThanOrEqualTo(a.get("valor"), f.maximo()));
			}
			if (Boolean.TRUE.equals(f.soDisponiveis())) {
				regras.add(cb.isTrue(a.get("disponivel")));
			}
			return cb.and(regras.toArray(Predicate[]::new));
		};
	}

}
