package br.com.myportf.condominio;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ComodidadeRepository extends JpaRepository<Comodidade, Long> {

	@Query("select c from Comodidade c where c.corretorId is null or c.corretorId = :corretorId order by c.nome")
	List<Comodidade> visiveisPara(Long corretorId);

	@Query("select c from Comodidade c where c.id in :ids and (c.corretorId is null or c.corretorId = :corretorId)")
	List<Comodidade> visiveisPara(Long corretorId, Collection<Long> ids);

}
