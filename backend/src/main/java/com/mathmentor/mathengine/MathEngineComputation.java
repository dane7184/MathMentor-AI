package com.mathmentor.mathengine;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Result of the engine's {@code POST /v1/compute}.
 *
 * @param inputLatex the problem as the engine read it
 * @param variable the variable solved for or worked with, if any
 * @param verified whether the result passed an independent check
 * @param verification how it was checked, or why it could not be
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record MathEngineComputation(String operation, @JsonProperty("input_latex") String inputLatex, String variable,
		@JsonProperty("result_latex") String resultLatex, boolean verified, String verification, List<Step> steps) {

	public MathEngineComputation {
		steps = (steps != null) ? List.copyOf(steps) : List.of();
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record Step(String description, @JsonProperty("expression_latex") String expressionLatex,
			boolean verified) {
	}

}
