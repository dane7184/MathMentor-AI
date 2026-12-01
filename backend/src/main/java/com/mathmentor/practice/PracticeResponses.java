package com.mathmentor.practice;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;

/** The shapes the practice API returns. */
public final class PracticeResponses {

	private PracticeResponses() {
	}

	/** @param questions present only when one set is read */
	public record SetResponse(UUID id, PracticeTopic topic, String topicLabel, Difficulty difficulty, long questionCount,
			long solvedCount, Instant createdAt,
			@JsonInclude(JsonInclude.Include.NON_NULL) List<QuestionResponse> questions) {
	}

	/**
	 * @param attempts how many answers the student has given
	 * @param solved whether one of them was right
	 * @param answerLatex the engine's answer; null until the question is solved or the
	 * student has used the attempts after which it is revealed
	 */
	public record QuestionResponse(UUID id, int position, String instruction, String questionLatex, int attempts,
			boolean solved, String answerLatex) {
	}

	/**
	 * @param attemptNumber which attempt this was, from 1
	 * @param attemptsLeft how many more answers the question accepts
	 * @param answerLatex the engine's answer, once revealed (see {@link QuestionResponse})
	 */
	public record AttemptResponse(boolean correct, int attemptNumber, int attemptsLeft, String answerLatex) {
	}

	public record TopicOption(PracticeTopic topic, String label) {
	}

	public record OptionsResponse(List<TopicOption> topics, List<Difficulty> difficulties, int maxQuestions) {
	}

	/**
	 * @param questions questions generated for the user in this topic
	 * @param attempted questions answered at least once
	 * @param solved questions eventually answered correctly
	 * @param solvedFirstTry questions answered correctly on the first attempt
	 */
	public record TopicProgressResponse(PracticeTopic topic, String label, long questions, long attempted, long solved,
			long solvedFirstTry) {
	}

	public record ProgressResponse(List<TopicProgressResponse> topics, long questions, long attempted, long solved,
			long solvedFirstTry) {
	}

}
