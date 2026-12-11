package vn.sotro.auth;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OwnerRepository extends JpaRepository<Owner, Long> {

	Optional<Owner> findByPhone(String phone);

	boolean existsByPhone(String phone);

	@Query("select count(o) > 0 from Owner o where o.id = :id and o.disabledAt is not null")
	boolean isLoginDisabled(@Param("id") Long id);

}
