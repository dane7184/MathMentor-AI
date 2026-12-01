package com.mathmentor.common;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Envelope used by every REST endpoint so clients can handle success and failure the
 * same way.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(boolean success, T data, ApiError error, Instant timestamp) {

	public record ApiError(String code, String message) {
	}

	public static <T> ApiResponse<T> ok(T data) {
		return new ApiResponse<>(true, data, null, Instant.now());
	}

	public static <T> ApiResponse<T> failure(String code, String message) {
		return new ApiResponse<>(false, null, new ApiError(code, message), Instant.now());
	}

}
