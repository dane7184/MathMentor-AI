package com.mathmentor.tutor;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/**
 * What the model returns when asked to explain a solution. The property descriptions are
 * part of the JSON schema the model is given.
 */
public record SolutionExplanation(
		@JsonPropertyDescription("The area of mathematics this problem belongs to, in two to four words, "
				+ "for example 'Linear equations' or 'Integration by parts'.") String topic,
		@JsonPropertyDescription("The concepts a student needs to understand this solution, most important first. "
				+ "Two to five short noun phrases.") List<String> concepts,
		@JsonPropertyDescription("One entry for every step of the solution, in order.") List<StepExplanation> steps) {

	public record StepExplanation(
			@JsonPropertyDescription("The number of the step being explained, as given in the solution.") int number,
			@JsonPropertyDescription("Why this step is valid and why it is a sensible move, in one to three "
					+ "sentences for a student. Write any mathematics as LaTeX between \\( and \\).") String explanation) {
	}

}
