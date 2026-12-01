package com.mathmentor.solution;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * @param inputLatex the problem as the math engine read it
 * @param resultLatex the answer
 * @param verified whether the answer passed an independent check
 * @param verification how it was checked, or why it could not be
 */
public record SolutionResponse(UUID id, UUID problemId, String operation, SolutionStatus status, String inputLatex,
		String variable, String resultLatex, boolean verified, String verification, List<StepResponse> steps,
		List<String> concepts, Instant createdAt) {

	/**
	 * @param description what the engine did in this step
	 * @param explanation the tutor's explanation; null until the tutor exists
	 * @param verified whether this step was independently checked
	 */
	public record StepResponse(int number, String description, String expressionLatex, String explanation,
			boolean verified) {
	}

	public static SolutionResponse from(Solution solution) {
		List<StepResponse> steps = solution.getSteps()
			.stream()
			.map((step) -> new StepResponse(step.getStepNumber(), step.getDescription(), step.getExpressionLatex(),
					step.getExplanation(), step.isVerified()))
			.toList();
		return new SolutionResponse(solution.getId(), solution.getProblemId(), solution.getOperation(),
				solution.getStatus(), solution.getInputLatex(), solution.getVariable(), solution.getFinalAnswerLatex(),
				solution.isVerified(), solution.getVerificationDetail(), steps, solution.getConcepts(),
				solution.getCreatedAt());
	}

}
