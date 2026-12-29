package br.com.myportf.anuncio;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface AnuncioRepository extends JpaRepository<Anuncio, Long>, JpaSpecificationExecutor<Anuncio> {

	Optional<Anuncio> findByIdAndCorretorId(Long id, Long corretorId);

	/** A trava impede que envios simultâneos ultrapassem o limite de fotos. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<Anuncio> findWithLockByIdAndCorretorId(Long id, Long corretorId);

	Optional<Anuncio> findByIdAndCorretorIdAndStatus(Long id, Long corretorId, StatusAnuncio status);

	@Query("""
			select a from Anuncio a where a.corretorId = :corretorId
			and (:busca = '' or a.titulo like concat('%', :busca, '%') or a.bairro like concat('%', :busca, '%')
				or a.cidade like concat('%', :busca, '%'))
			order by a.atualizadoEm desc, a.id desc""")
	Page<Anuncio> buscar(Long corretorId, String busca, Pageable pagina);

	@Query("select a.id from Anuncio a where a.condominioId = :condominioId")
	List<Long> idsPorCondominio(Long condominioId);

	@Query("select distinct a.cidade from Anuncio a where a.corretorId = :corretorId and a.status = br.com.myportf.anuncio.StatusAnuncio.PUBLICADO order by a.cidade")
	List<String> cidadesPublicadas(Long corretorId);

	@Query("select distinct a.tipoImovel from Anuncio a where a.corretorId = :corretorId and a.status = br.com.myportf.anuncio.StatusAnuncio.PUBLICADO")
	List<TipoImovel> tiposPublicados(Long corretorId);

}
