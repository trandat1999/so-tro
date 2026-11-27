package vn.sotro.auth;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

	Optional<RefreshToken> findByTokenHash(String tokenHash);

	/**
	 * Tìm theo hash và khóa dòng trong giao dịch, để hai lần làm mới đồng thời cùng một token không cùng thành công
	 * (lần thứ hai thấy token đã thu hồi và bị coi là dùng lại).
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select t from RefreshToken t where t.tokenHash = :tokenHash")
	Optional<RefreshToken> lockByTokenHash(@Param("tokenHash") String tokenHash);

	/** Thu hồi mọi refresh token còn hiệu lực của một chủ trọ (khi phát hiện token bị dùng lại). */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("update RefreshToken t set t.revokedAt = :now, t.updatedAt = :now "
			+ "where t.ownerId = :ownerId and t.revokedAt is null")
	int revokeAllActive(@Param("ownerId") Long ownerId, @Param("now") Instant now);

	/** Xóa token đã hết hạn, hoặc đã bị thu hồi từ trước {@code revokedBefore}. */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("delete from RefreshToken t where t.expiresAt < :now or t.revokedAt < :revokedBefore")
	int deleteStale(@Param("now") Instant now, @Param("revokedBefore") Instant revokedBefore);

}