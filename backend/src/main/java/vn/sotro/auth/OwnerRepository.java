package vn.sotro.auth;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OwnerRepository extends JpaRepository<Owner, Long> {

	Optional<Owner> findByPhone(String phone);

	boolean existsByPhone(String phone);

}
