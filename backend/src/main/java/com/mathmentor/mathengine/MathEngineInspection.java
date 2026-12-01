package com.mathmentor.mathengine;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Result of the engine's {@code POST /v1/inspect}: what a problem is, without solving it.
 *
 * @param inputLatex the problem as the engine read it
 * @param kind {@code equation}, {@code inequality} or {@code expression}
 * @param variables the variables in the problem, sorted
 * @param operations the operations that make sense for it, in the engine's spelling
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record MathEngineInspection(@JsonProperty("input_latex") String inputLatex, String kind, List<String> variables,
		List<String> operations) {

	public MathEngineInspection {
		variables = (variables != null) ? List.copyOf(variables) : List.of();
		operations = (operations != null) ? List.copyOf(operations) : List.of();
	}

}
