package br.com.myportf.condominio;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CondominioRepository extends JpaRepository<Condominio, Long> {

	@EntityGraph(attributePaths = "comodidades")
	List<Condominio> findByCorretorIdOrderByNome(Long corretorId);

	@EntityGraph(attributePaths = "comodidades")
	Optional<Condominio> findByIdAndCorretorId(Long id, Long corretorId);

	boolean existsByIdAndCorretorId(Long id, Long corretorId);

}
