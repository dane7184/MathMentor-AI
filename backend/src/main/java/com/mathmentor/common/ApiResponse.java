package com.mathmentor.common;

import java.time.Instant;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Envelope used by every REST endpoint so clients can handle success and failure the
 * same way.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(boolean success, T data, ApiError error, Instant timestamp) {

	/**
	 * @param code stable, machine-readable identifier (for example {@code EMAIL_TAKEN})
	 * @param message human-readable explanation
	 * @param fields per-field messages, present only for validation errors
	 */
	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record ApiError(String code, String message, Map<String, String> fields) {
	}

	public static <T> ApiResponse<T> ok(T data) {
		return new ApiResponse<>(true, data, null, Instant.now());
	}

	public static <T> ApiResponse<T> failure(String code, String message) {
		return failure(code, message, null);
	}

	public static <T> ApiResponse<T> failure(String code, String message, Map<String, String> fields) {
		return new ApiResponse<>(false, null, new ApiError(code, message, fields), Instant.now());
	}

}
