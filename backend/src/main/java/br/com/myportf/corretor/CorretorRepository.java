package br.com.myportf.corretor;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CorretorRepository extends JpaRepository<Corretor, Long> {

	Optional<Corretor> findByUsuarioId(Long usuarioId);

	Optional<Corretor> findBySlugAndAtivoTrue(String slug);

	boolean existsBySlug(String slug);

}
