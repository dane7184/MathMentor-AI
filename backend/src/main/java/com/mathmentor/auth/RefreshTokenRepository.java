package com.mathmentor.auth;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

	Optional<RefreshToken> findByTokenHash(String tokenHash);

	/**
	 * Revokes a token if it is still active.
	 * @return 1 if this call revoked it, 0 if it was already revoked (so two concurrent
	 * uses of one token cannot both succeed)
	 */
	@Modifying
	@Query("update RefreshToken t set t.revokedAt = :now where t.id = :id and t.revokedAt is null")
	int revoke(@Param("id") UUID id, @Param("now") Instant now);

	@Modifying
	@Query("update RefreshToken t set t.revokedAt = :now where t.userId = :userId and t.revokedAt is null")
	int revokeAllForUser(@Param("userId") UUID userId, @Param("now") Instant now);

	@Modifying
	@Query("delete from RefreshToken t where t.userId = :userId and t.expiresAt < :now")
	int deleteExpiredForUser(@Param("userId") UUID userId, @Param("now") Instant now);

}
