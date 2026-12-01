package com.mathmentor.practice;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PracticeSetRepository extends JpaRepository<PracticeSet, UUID> {

	Page<PracticeSet> findByUserId(UUID userId, Pageable pageable);

	Optional<PracticeSet> findByIdAndUserId(UUID id, UUID userId);

	/** The set with its questions loaded, for use outside a transaction. */
	@EntityGraph(attributePaths = "questions")
	Optional<PracticeSet> findWithQuestionsByIdAndUserId(UUID id, UUID userId);

}
