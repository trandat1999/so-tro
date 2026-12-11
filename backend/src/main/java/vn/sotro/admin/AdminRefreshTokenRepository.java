package vn.sotro.admin;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AdminRefreshTokenRepository extends JpaRepository<AdminRefreshToken, Long> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select t from AdminRefreshToken t where t.tokenHash = :tokenHash")
	Optional<AdminRefreshToken> lockByTokenHash(@Param("tokenHash") String tokenHash);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("update AdminRefreshToken t set t.revokedAt = :now, t.updatedAt = :now "
			+ "where t.adminId = :adminId and t.revokedAt is null")
	int revokeAllActive(@Param("adminId") Long adminId, @Param("now") Instant now);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("delete from AdminRefreshToken t where t.adminId = :adminId")
	int deleteByAdminId(@Param("adminId") Long adminId);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("delete from AdminRefreshToken t where t.expiresAt < :now or t.revokedAt < :revokedBefore")
	int deleteStale(@Param("now") Instant now, @Param("revokedBefore") Instant revokedBefore);

}
