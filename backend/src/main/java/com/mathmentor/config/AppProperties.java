package com.mathmentor.config;

import java.time.Duration;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Application settings bound from {@code mathmentor.*}. Values come from environment
 * variables (see application.yml), so a missing or malformed setting fails at startup.
 */
@Validated
@ConfigurationProperties(prefix = "mathmentor")
public record AppProperties(@NotNull @Valid MathEngine mathEngine, @NotNull @Valid Cors cors,
		@NotNull @Valid Security security) {

	public record MathEngine(@NotBlank String baseUrl, @NotNull Duration connectTimeout,
			@NotNull Duration readTimeout) {
	}

	public record Cors(@NotEmpty List<String> allowedOrigins) {
	}

	/**
	 * @param jwtSecret key that signs access tokens; HMAC-SHA256 needs at least 256 bits
	 * @param accessTokenTtl lifetime of an access token
	 * @param refreshTokenTtl lifetime of a refresh token
	 */
	public record Security(
			@NotBlank(message = "JWT_SECRET must be set") @Size(min = 32,
					message = "JWT_SECRET must be at least 32 characters") String jwtSecret,
			@NotNull Duration accessTokenTtl, @NotNull Duration refreshTokenTtl) {
	}

}
