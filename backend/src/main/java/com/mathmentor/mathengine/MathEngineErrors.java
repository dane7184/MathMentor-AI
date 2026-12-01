package com.mathmentor.mathengine;

import com.mathmentor.common.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.http.HttpStatus;

/** Turns math-engine failures into API errors the client can act on. */
public final class MathEngineErrors {

	private static final Logger log = LoggerFactory.getLogger(MathEngineErrors.class);

	private MathEngineErrors() {
	}

	/** HTTP 422 with the engine's own code and message, which are written for the user. */
	public static ApiException from(MathEngineRejectedException ex) {
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, ex.getCode(), ex.getMessage());
	}

	public static ApiException from(MathEngineUnavailableException ex) {
		log.warn("Math engine unavailable: {}", ex.getMessage());
		return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "MATH_ENGINE_UNAVAILABLE",
				"The math engine is not available right now. Try again in a moment.");
	}

}
