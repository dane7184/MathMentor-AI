package com.mathmentor.practice;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PracticeAttemptRepository extends JpaRepository<PracticeAttempt, UUID> {

	List<PracticeAttempt> findByUserIdAndQuestionIdOrderByCreatedAtDesc(UUID userId, UUID questionId);

}
