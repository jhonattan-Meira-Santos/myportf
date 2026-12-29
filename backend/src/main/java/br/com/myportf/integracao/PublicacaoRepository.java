package br.com.myportf.integracao;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface PublicacaoRepository extends JpaRepository<Publicacao, Long> {

	List<Publicacao> findByAnuncioIdInOrderByCanal(Collection<Long> anuncioIds);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	List<Publicacao> findWithLockByAnuncioId(Long anuncioId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<Publicacao> findWithLockById(Long id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<Publicacao> findWithLockByIdAndCorretorIdAndAnuncioIdIsNull(Long id, Long corretorId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	List<Publicacao> findWithLockByCorretorIdAndSituacao(Long corretorId, Situacao situacao);

	/** Posts de anúncios já excluídos que ainda não saíram da rede. */
	List<Publicacao> findByCorretorIdAndAnuncioIdIsNullOrderById(Long corretorId);

	@Query(nativeQuery = true, value = """
			select p.* from publicacao p join corretor c on c.id = p.corretor_id
			where c.ativo and p.proxima_execucao <= :agora
			and (p.bloqueado_ate is null or p.bloqueado_ate < :agora)
			order by p.proxima_execucao limit :limite for update of p skip locked""")
	List<Publicacao> travarVencidas(Instant agora, int limite);

}
