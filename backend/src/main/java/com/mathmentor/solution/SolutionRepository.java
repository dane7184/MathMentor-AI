package com.mathmentor.solution;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SolutionRepository extends JpaRepository<Solution, UUID> {

	/** Newest first, with the steps of each solution loaded. */
	@EntityGraph(attributePaths = "steps")
	List<Solution> findByProblemIdOrderByCreatedAtDesc(UUID problemId);

	@EntityGraph(attributePaths = "steps")
	Optional<Solution> findByIdAndProblemId(UUID id, UUID problemId);

}
