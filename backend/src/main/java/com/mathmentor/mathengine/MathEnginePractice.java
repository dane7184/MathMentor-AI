package com.mathmentor.mathengine;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/** Result of the engine's {@code POST /v1/practice/generate}. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record MathEnginePractice(String topic, String difficulty, List<Question> questions) {

	public MathEnginePractice {
		questions = (questions != null) ? List.copyOf(questions) : List.of();
	}

	/**
	 * @param operation what the question asks for, in the engine's spelling
	 * @param instruction what the student is asked to do
	 * @param answerLatex the engine's verified answer
	 */
	@JsonIgnoreProperties(ignoreUnknown = true)
	public record Question(@JsonProperty("question_latex") String questionLatex, String operation, String variable,
			String instruction, @JsonProperty("answer_latex") String answerLatex) {
	}

}
