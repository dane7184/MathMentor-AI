package com.mathmentor.config;

import java.time.Duration;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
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
		@NotNull @Valid Security security, @NotNull @Valid Ai ai) {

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

	/**
	 * The language model behind the tutor.
	 *
	 * @param provider which provider to use; {@code NONE} switches the tutor off
	 * @param apiKey the provider's API key; required unless the provider is {@code NONE}
	 * @param baseUrl overrides the provider's address (tests only); null for the default
	 * @param refusalFallback whether a request declined by the provider's safety filter may
	 * be retried on the provider's recommended fallback model
	 */
	public record Ai(@NotNull Provider provider, String apiKey, @NotBlank String model, @NotBlank String effort,
			@Min(256) long maxOutputTokens, @NotNull Duration requestTimeout, @Min(0) int maxRetries,
			boolean refusalFallback, String baseUrl) {

		public enum Provider {

			NONE, ANTHROPIC

		}

		@AssertTrue(message = "LLM_API_KEY must be set when LLM_PROVIDER is not 'none'")
		public boolean isApiKeyPresentWhenNeeded() {
			return this.provider == Provider.NONE || (this.apiKey != null && !this.apiKey.isBlank());
		}

	}

}
