package br.com.myportf.anuncio;

import br.com.myportf.foto.FotoArmazenamento;
import br.com.myportf.integracao.PublicacaoDto;
import java.math.BigDecimal;
import java.util.List;

public final class AnuncioDtos {

	public record FotoDto(Long id, String url, String miniatura, int largura, int altura) {

		public static FotoDto de(AnuncioFoto f) {
			return new FotoDto(f.getId(), "/midia/" + f.getArquivo(),
					"/midia/" + FotoArmazenamento.miniatura(f.getArquivo()), f.getLargura(), f.getAltura());
		}

	}

	public record Resumo(Long id, String titulo, Finalidade finalidade, TipoImovel tipoImovel, String tipoRotulo,
			BigDecimal valor, String bairro, String cidade, String uf, int quartos, int banheiros, int vagas,
			boolean disponivel, StatusAnuncio status, String capa) {

		public static Resumo de(Anuncio a, AnuncioFoto capa) {
			return new Resumo(a.getId(), a.getTitulo(), a.getFinalidade(), a.getTipoImovel(),
					a.getTipoImovel().rotulo(), a.getValor(), a.getBairro(), a.getCidade(), a.getUf(), a.getQuartos(),
					a.getBanheiros(), a.getVagas(), a.isDisponivel(), a.getStatus(),
					capa == null ? null : "/midia/" + FotoArmazenamento.miniatura(capa.getArquivo()));
		}

	}

	public record ItemPainel(Resumo anuncio, List<PublicacaoDto> publicacoes) {
	}

	public record Detalhe(Long id, String titulo, String descricao, Finalidade finalidade, TipoImovel tipoImovel,
			BigDecimal valor, BigDecimal valorCondominio, BigDecimal valorIptu, Periodicidade iptuPeriodicidade,
			String cep, String logradouro, String numero, String complemento, String bairro, String cidade, String uf,
			int quartos, int banheiros, int vagas, boolean disponivel, Long condominioId, StatusAnuncio status,
			String urlPublica, List<FotoDto> fotos, List<PublicacaoDto> publicacoes) {
	}

	public record Pagina<T>(List<T> itens, int pagina, int totalPaginas, long total) {
	}

	private AnuncioDtos() {
	}

}
