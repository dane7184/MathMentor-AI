package com.mathmentor.auth;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EmailTokenRepository extends JpaRepository<EmailToken, UUID> {

	Optional<EmailToken> findByTokenHash(String tokenHash);

	boolean existsByUserIdAndPurposeAndCreatedAtAfter(UUID userId, EmailToken.Purpose purpose, Instant createdAt);

	/**
	 * Marks a token used if it has not been.
	 * @return 1 if this call used it, 0 if it was used already (so two concurrent uses of
	 * one token cannot both succeed)
	 */
	@Modifying
	@Query("update EmailToken t set t.usedAt = :now where t.id = :id and t.usedAt is null")
	int markUsed(@Param("id") UUID id, @Param("now") Instant now);

	/** Removes a user's tokens of one kind: a new link replaces the ones sent before. */
	@Modifying
	@Query("delete from EmailToken t where t.userId = :userId and t.purpose = :purpose")
	int deleteForUser(@Param("userId") UUID userId, @Param("purpose") EmailToken.Purpose purpose);

}
