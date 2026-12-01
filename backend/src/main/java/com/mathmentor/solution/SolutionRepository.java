package com.mathmentor.solution;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SolutionRepository extends JpaRepository<Solution, UUID> {

	List<Solution> findByProblemIdOrderByCreatedAtDesc(UUID problemId);

}
