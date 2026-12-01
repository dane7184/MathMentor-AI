package com.mathmentor.mathengine;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Result of the engine's {@code POST /v1/practice/check}.
 *
 * @param correct whether the student's answer is mathematically right
 * @param expectedLatex the engine's own answer to the question
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record MathEngineAnswerCheck(Boolean correct, @JsonProperty("expected_latex") String expectedLatex) {
}
