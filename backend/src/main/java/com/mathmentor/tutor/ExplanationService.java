package com.mathmentor.tutor;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import com.mathmentor.ai.AiDeclinedException;
import com.mathmentor.ai.AiUnavailableException;
import com.mathmentor.ai.TutorModel;
import com.mathmentor.common.ApiException;
import com.mathmentor.problem.Problem;
import com.mathmentor.problem.ProblemService;
import com.mathmentor.solution.Solution;
import com.mathmentor.solution.SolutionService;
import com.mathmentor.solution.SolutionStep;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Asks the tutor model to explain a solution the math engine has already produced.
 * <p>
 * The model receives the engine's steps and returns words about them: an explanation per
 * step, the topic, and the concepts involved. Those are the only things stored. The
 * expressions, the answer and the verified flags stay exactly as the engine gave them;
 * nothing the model writes can change them.
 */
@Service
public class ExplanationService {

	private static final Logger log = LoggerFactory.getLogger(ExplanationService.class);

	static final int MAX_EXPLANATION_LENGTH = 2000;

	static final int MAX_CONCEPTS = 8;

	static final int MAX_LABEL_LENGTH = 80;

	static final String INSTRUCTIONS = """
			You are a mathematics tutor explaining a worked solution to a student.

			The solution below was computed and checked by a symbolic math engine. It is correct \
			as given. Your job is to explain it, not to redo it: for each step, say why the step is \
			valid and why it is a sensible thing to do at that point, so the student could make the \
			same move on a similar problem. Do not change, correct, or add to the mathematics, and do \
			not introduce results that are not in the solution. If a step or the answer is marked as \
			not verified, mention in that step's explanation that the engine could not confirm it \
			independently.

			Write for a student meeting this topic for the first time: plain words, short sentences, \
			no praise or filler. Write mathematics as LaTeX between \\( and \\). Explain every step, \
			using the step numbers you are given.""";

	private final ProblemService problems;

	private final SolutionService solutions;

	private final TutorModel tutorModel;

	public ExplanationService(ProblemService problems, SolutionService solutions, TutorModel tutorModel) {
		this.problems = problems;
		this.solutions = solutions;
		this.tutorModel = tutorModel;
	}

	/**
	 * Generates and stores explanations for a solution, replacing any it already has. Not
	 * transactional: the model call can take a while and must not hold a database connection.
	 */
	public Solution explain(UUID userId, UUID problemId, UUID solutionId) {
		Problem problem = this.problems.get(userId, problemId);
		Solution solution = this.solutions.get(userId, problemId, solutionId);

		SolutionExplanation explanation;
		try {
			explanation = this.tutorModel.generateStructured(INSTRUCTIONS, describe(problem, solution),
					SolutionExplanation.class);
		}
		catch (AiUnavailableException ex) {
			throw TutorErrors.from(ex);
		}
		catch (AiDeclinedException ex) {
			throw TutorErrors.from(ex);
		}

		Map<Integer, String> stepExplanations = stepExplanations(solution, explanation);
		String topic = label((explanation != null) ? explanation.topic() : null);
		if (topic != null) {
			this.problems.setTopic(userId, problemId, topic);
		}
		return this.solutions.applyExplanation(userId, problemId, solutionId, stepExplanations, concepts(explanation));
	}

	/** The solution as text for the model. Everything in it comes from the math engine. */
	static String describe(Problem problem, Solution solution) {
		StringBuilder text = new StringBuilder();
		text.append("Problem as the student wrote it (LaTeX): ").append(problem.getInputLatex()).append('\n');
		text.append("Problem as the engine read it (LaTeX): ").append(solution.getInputLatex()).append('\n');
		text.append("Operation: ").append(solution.getOperation()).append('\n');
		if (solution.getVariable() != null) {
			text.append("Variable: ").append(solution.getVariable()).append('\n');
		}
		text.append("\nSteps:\n");
		for (SolutionStep step : solution.getSteps()) {
			text.append("Step ")
				.append(step.getStepNumber())
				.append(step.isVerified() ? " (verified)" : " (NOT verified)")
				.append(": ")
				.append(step.getDescription())
				.append("\n  Result of this step (LaTeX): ")
				.append(step.getExpressionLatex())
				.append('\n');
		}
		text.append("\nFinal answer (LaTeX): ").append(solution.getFinalAnswerLatex()).append('\n');
		text.append("Answer verified by the engine: ").append(solution.isVerified() ? "yes" : "NO").append('\n');
		text.append("How it was checked: ").append(solution.getVerificationDetail()).append('\n');
		return text.toString();
	}

	/**
	 * Keeps the explanations that belong to real steps. The model must cover every step;
	 * a partial answer is rejected rather than stored, so a solution is never half-explained.
	 */
	private static Map<Integer, String> stepExplanations(Solution solution, SolutionExplanation explanation) {
		Map<Integer, String> byNumber = new LinkedHashMap<>();
		if (explanation != null && explanation.steps() != null) {
			for (SolutionExplanation.StepExplanation step : explanation.steps()) {
				if (step != null && step.explanation() != null && !step.explanation().isBlank()) {
					byNumber.putIfAbsent(step.number(), truncate(step.explanation().strip(), MAX_EXPLANATION_LENGTH));
				}
			}
		}
		List<Integer> expected = solution.getSteps().stream().map(SolutionStep::getStepNumber).toList();
		byNumber.keySet().retainAll(expected);
		if (!byNumber.keySet().containsAll(expected)) {
			log.warn("Tutor model explained steps {} of solution {}, expected {}", byNumber.keySet(), solution.getId(),
					expected);
			throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "AI_UNAVAILABLE",
					"The tutor's explanation was incomplete. Try again.");
		}
		return byNumber;
	}

	private static List<String> concepts(SolutionExplanation explanation) {
		if (explanation == null || explanation.concepts() == null) {
			return List.of();
		}
		return explanation.concepts()
			.stream()
			.map(ExplanationService::label)
			.filter(Objects::nonNull)
			.distinct()
			.limit(MAX_CONCEPTS)
			.toList();
	}

	/** A short display label, or null if there is nothing usable. */
	private static String label(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		return truncate(value.strip(), MAX_LABEL_LENGTH);
	}

	private static String truncate(String value, int maxLength) {
		return (value.length() <= maxLength) ? value : value.substring(0, maxLength);
	}

}
