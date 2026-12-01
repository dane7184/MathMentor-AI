package com.mathmentor.tutor;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, UUID> {

	List<ChatMessage> findBySessionIdOrderByPositionAsc(UUID sessionId);

	/** The position of the last message, or 0 for an empty session. */
	@Query("select coalesce(max(m.position), 0) from ChatMessage m where m.sessionId = :sessionId")
	int findLastPosition(@Param("sessionId") UUID sessionId);

}
