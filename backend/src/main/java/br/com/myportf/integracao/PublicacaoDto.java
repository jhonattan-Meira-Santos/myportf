package br.com.myportf.integracao;

import java.time.Instant;

public record PublicacaoDto(Long id, Canal canal, String canalRotulo, boolean vinculado, Situacao situacao,
		String titulo, String link, String erro, Instant sincronizadoEm) {

	static PublicacaoDto de(Publicacao p) {
		return new PublicacaoDto(p.getId(), p.getCanal(), p.getCanal().rotulo(), p.isVinculado(), p.getSituacao(),
				p.getTitulo(), p.getLink(), p.getErro(), p.getSincronizadoEm());
	}

}
