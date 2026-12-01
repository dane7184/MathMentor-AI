package com.mathmentor.image;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/**
 * What the vision model returns for a photo of a problem. The property descriptions are
 * part of the JSON schema the model is given.
 */
public record RecognizedProblem(
		@JsonPropertyDescription("True if the image shows a mathematics problem, equation or expression that "
				+ "can be transcribed. False for anything else, or if it is too blurred to read.") boolean containsMath,
		@JsonPropertyDescription("The problem transcribed as LaTeX, exactly as written, with no surrounding "
				+ "delimiters and no solution. Empty if containsMath is false.") String latex,
		@JsonPropertyDescription("Empty if the transcription is certain. Otherwise one short sentence telling the "
				+ "student what to double-check, for example which symbol was hard to read, or that the image "
				+ "showed several problems and only the first was transcribed.") String note) {
}
