package vn.sotro.auth;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PasswordResetCodeRepository extends JpaRepository<PasswordResetCode, Long> {

	Optional<PasswordResetCode> findByOwnerId(Long ownerId);

	/** Khóa dòng khi kiểm tra mã, để hai lần nhập đồng thời không cùng vượt qua số lần cho phép. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select c from PasswordResetCode c where c.ownerId = :ownerId")
	Optional<PasswordResetCode> lockByOwnerId(@Param("ownerId") Long ownerId);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("delete from PasswordResetCode c where c.ownerId = :ownerId")
	int deleteByOwnerId(@Param("ownerId") Long ownerId);

}
