package br.com.myportf.anuncio;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AnuncioFotoRepository extends JpaRepository<AnuncioFoto, Long> {

	List<AnuncioFoto> findByAnuncioIdOrderByOrdemAscIdAsc(Long anuncioId);

	int countByAnuncioId(Long anuncioId);

	@Query("select coalesce(max(f.ordem), -1) from AnuncioFoto f where f.anuncioId = :anuncioId")
	int maiorOrdem(Long anuncioId);

	@Query("""
			select f from AnuncioFoto f where f.anuncioId in :anuncioIds
			and f.ordem = (select min(g.ordem) from AnuncioFoto g where g.anuncioId = f.anuncioId)""")
	List<AnuncioFoto> capas(Collection<Long> anuncioIds);

}
