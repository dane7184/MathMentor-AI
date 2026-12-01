package com.mathmentor.problem;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProblemRepository extends JpaRepository<Problem, UUID> {

	Page<Problem> findByUserId(UUID userId, Pageable pageable);

	Optional<Problem> findByIdAndUserId(UUID id, UUID userId);

}
