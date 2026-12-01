package com.mathmentor.tutor;

import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatSessionRepository extends JpaRepository<ChatSession, UUID> {

	Page<ChatSession> findByUserId(UUID userId, Pageable pageable);

	Optional<ChatSession> findByIdAndUserId(UUID id, UUID userId);

	/**
	 * Loads a session and locks its row until the transaction ends, so two requests cannot
	 * append to the same conversation at once.
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select s from ChatSession s where s.id = :id and s.userId = :userId")
	Optional<ChatSession> findForUpdate(@Param("id") UUID id, @Param("userId") UUID userId);

}
