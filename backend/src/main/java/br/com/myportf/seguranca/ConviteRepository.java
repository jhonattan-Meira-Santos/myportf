package br.com.myportf.seguranca;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface ConviteRepository extends JpaRepository<Convite, Long> {

	Optional<Convite> findByTokenHash(String tokenHash);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<Convite> findWithLockByTokenHash(String tokenHash);

	void deleteByUsuarioId(Long usuarioId);

}
