package com.mathmentor.mathengine;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/** Health payload returned by the math engine's {@code GET /health}. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record MathEngineHealth(String status, String version, @JsonProperty("sympy_version") String sympyVersion) {

	public boolean isOk() {
		return "ok".equalsIgnoreCase(this.status);
	}

}
