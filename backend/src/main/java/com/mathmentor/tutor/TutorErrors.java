package com.mathmentor.tutor;

import com.mathmentor.ai.AiDeclinedException;
import com.mathmentor.ai.AiUnavailableException;
import com.mathmentor.common.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.http.HttpStatus;

/** Turns language-model failures into API errors the client can act on. */
final class TutorErrors {

	private static final Logger log = LoggerFactory.getLogger(TutorErrors.class);

	private TutorErrors() {
	}

	static ApiException from(AiUnavailableException ex) {
		if (!ex.isConfigured()) {
			return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "AI_NOT_CONFIGURED",
					"The tutor is not set up on this server.");
		}
		log.warn("Tutor model unavailable: {}", ex.getMessage());
		return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "AI_UNAVAILABLE",
				"The tutor is not available right now. Try again in a moment.");
	}

	static ApiException from(AiDeclinedException ex) {
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "AI_DECLINED",
				"The tutor could not respond to this. Try rephrasing it as a mathematics question.");
	}

}
