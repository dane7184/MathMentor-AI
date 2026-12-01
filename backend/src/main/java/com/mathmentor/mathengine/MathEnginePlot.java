package com.mathmentor.mathengine;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Result of the engine's {@code POST /v1/plot}.
 *
 * @param points [x, y] pairs; y is null where the function has no real value or is off the
 * chart
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record MathEnginePlot(@JsonProperty("input_latex") String inputLatex, String variable,
		List<List<Double>> points) {
}
