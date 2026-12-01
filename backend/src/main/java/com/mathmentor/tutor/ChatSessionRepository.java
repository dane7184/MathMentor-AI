package com.mathmentor.tutor;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatSessionRepository extends JpaRepository<ChatSession, UUID> {

	Page<ChatSession> findByUserId(UUID userId, Pageable pageable);

	Optional<ChatSession> findByIdAndUserId(UUID id, UUID userId);

}
