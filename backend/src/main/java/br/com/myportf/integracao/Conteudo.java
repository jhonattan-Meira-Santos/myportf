package br.com.myportf.integracao;

import br.com.myportf.anuncio.Finalidade;
import br.com.myportf.anuncio.Periodicidade;
import br.com.myportf.anuncio.TipoImovel;
import java.math.BigDecimal;
import java.util.List;

/** O que vai para as redes. A igualdade entre dois conteúdos decide se há algo a sincronizar. */
public record Conteudo(String titulo, String descricao, Finalidade finalidade, TipoImovel tipoImovel, BigDecimal valor,
		BigDecimal valorCondominio, BigDecimal valorIptu, Periodicidade iptuPeriodicidade, String bairro, String cidade,
		String uf, int quartos, int banheiros, int vagas, boolean disponivel, String condominio,
		List<String> comodidades, List<String> fotos, String url) {
}
