package com.mathmentor.solution;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mathmentor.common.ApiException;
import com.mathmentor.mathengine.MathEngineClient;
import com.mathmentor.mathengine.MathEngineComputation;
import com.mathmentor.mathengine.MathEngineRejectedException;
import com.mathmentor.mathengine.MathEngineUnavailableException;
import com.mathmentor.problem.Problem;
import com.mathmentor.problem.ProblemService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Produces solutions by sending a problem to the math engine and storing what comes back.
 * Every answer and every step originates in the engine; nothing here computes or alters
 * mathematics. Access goes through the problem, so a user only reaches their own.
 */
@Service
public class SolutionService {

	private static final Logger log = LoggerFactory.getLogger(SolutionService.class);

	private final ProblemService problems;

	private final SolutionRepository solutions;

	private final MathEngineClient mathEngine;

	public SolutionService(ProblemService problems, SolutionRepository solutions, MathEngineClient mathEngine) {
		this.problems = problems;
		this.solutions = solutions;
		this.mathEngine = mathEngine;
	}

	/**
	 * Runs an operation on a problem and saves the result. Deliberately not transactional:
	 * the engine call can take seconds and must not hold a database connection.
	 */
	public Solution create(UUID userId, UUID problemId, CreateSolutionRequest request) {
		Problem problem = this.problems.get(userId, problemId);

		MathEngineComputation computation;
		try {
			computation = this.mathEngine.compute(request.operation(), problem.getInputLatex(), request.variable());
		}
		catch (MathEngineRejectedException ex) {
			throw new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, ex.getCode(), ex.getMessage());
		}
		catch (MathEngineUnavailableException ex) {
			log.warn("Math engine unavailable: {}", ex.getMessage());
			throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "MATH_ENGINE_UNAVAILABLE",
					"The math engine is not available right now. Try again in a moment.");
		}

		Solution solution = new Solution(problem.getId(), request.operation().name());
		for (MathEngineComputation.Step step : computation.steps()) {
			solution.addStep(step.description(), step.expressionLatex(), step.verified());
		}
		solution.complete(computation.inputLatex(), computation.variable(), computation.resultLatex(),
				computation.verified(), computation.verification());
		return this.solutions.save(solution);
	}

	/** Stores the tutor's explanations and concepts on a solution and returns it reloaded. */
	@Transactional
	public Solution applyExplanation(UUID userId, UUID problemId, UUID solutionId, Map<Integer, String> stepExplanations,
			List<String> concepts) {
		Solution solution = get(userId, problemId, solutionId);
		solution.explainSteps(stepExplanations);
		solution.setConcepts(concepts);
		return this.solutions.saveAndFlush(solution);
	}

	public List<Solution> list(UUID userId, UUID problemId) {
		Problem problem = this.problems.get(userId, problemId);
		return this.solutions.findByProblemIdOrderByCreatedAtDesc(problem.getId());
	}

	public Solution get(UUID userId, UUID problemId, UUID solutionId) {
		Problem problem = this.problems.get(userId, problemId);
		return this.solutions.findByIdAndProblemId(solutionId, problem.getId())
			.orElseThrow(() -> ApiException.notFound("Solution"));
	}

}
