package com.mathmentor.problem;

import java.time.Instant;
import java.util.UUID;

public record ProblemResponse(UUID id, String title, String inputLatex, ProblemSource source, String topic,
		Instant createdAt, Instant updatedAt) {

	public static ProblemResponse from(Problem problem) {
		return new ProblemResponse(problem.getId(), problem.getTitle(), problem.getInputLatex(), problem.getSource(),
				problem.getTopic(), problem.getCreatedAt(), problem.getUpdatedAt());
	}

}
