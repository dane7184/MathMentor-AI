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
		@NotNull @Valid Security security, @NotNull @Valid Ai ai, @NotNull @Valid Storage storage,
		@NotNull @Valid RateLimit rateLimit, @NotNull @Valid Mail mail) {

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
	public record Ai(@NotNull Provider provider, String apiKey, @NotBlank String model, String visionModel,
			@NotBlank String effort,
			@Min(256) long maxOutputTokens, @NotNull Duration requestTimeout, @Min(0) int maxRetries,
			boolean refusalFallback, String baseUrl) {

		public enum Provider {

			NONE, ANTHROPIC

		}

		/** The model that reads images: the vision model if one is set, otherwise the main model. */
		public String effectiveVisionModel() {
			return (this.visionModel != null && !this.visionModel.isBlank()) ? this.visionModel : this.model;
		}

		@AssertTrue(message = "LLM_API_KEY must be set when LLM_PROVIDER is not 'none'")
		public boolean isApiKeyPresentWhenNeeded() {
			return this.provider == Provider.NONE || (this.apiKey != null && !this.apiKey.isBlank());
		}

	}

	/**
	 * Request limits per minute. See RateLimitFilter for what each one covers.
	 *
	 * @param authPerMinute sign-in endpoints, per client address
	 * @param aiPerMinute endpoints that call the language model, per user
	 * @param computePerMinute endpoints that call the math engine, per user
	 */
	public record RateLimit(boolean enabled, @Min(1) int authPerMinute, @Min(1) int aiPerMinute,
			@Min(1) int computePerMinute) {
	}

	/**
	 * How e-mail is sent (password reset, address verification).
	 *
	 * @param host the SMTP server; blank switches e-mail off
	 * @param username blank for a server that needs no sign-in
	 * @param startTls whether to require an encrypted connection (STARTTLS)
	 * @param from the address messages are sent from; required when a host is set
	 * @param appUrl the public address of the web application, which the links point to
	 */
	public record Mail(String host, @Min(1) int port, String username, String password, boolean startTls,
			String from, @NotBlank String appUrl) {

		public boolean enabled() {
			return this.host != null && !this.host.isBlank();
		}

		/** The address of a page of the web application, for use in a message. */
		public String link(String pathAndQuery) {
			return this.appUrl.replaceAll("/+$", "") + pathAndQuery;
		}

		@AssertTrue(message = "MAIL_FROM must be set when MAIL_HOST is set")
		public boolean isFromPresentWhenNeeded() {
			return !enabled() || (this.from != null && !this.from.isBlank());
		}

	}

	/**
	 * Where uploaded images are kept.
	 *
	 * @param directory used when the type is {@code FILESYSTEM}
	 * @param s3 used when the type is {@code S3}
	 */
	public record Storage(@NotNull Type type, String directory, @NotNull @Valid S3 s3) {

		public enum Type {

			FILESYSTEM, S3

		}

		/** @param endpoint address of an S3-compatible service; blank for AWS itself */
		public record S3(String endpoint, String region, String bucket, String accessKey, String secretKey) {
		}

		@AssertTrue(message = "STORAGE_DIRECTORY must be set when STORAGE_TYPE is 'filesystem'")
		public boolean isDirectoryPresentWhenNeeded() {
			return this.type != Type.FILESYSTEM || (this.directory != null && !this.directory.isBlank());
		}

		@AssertTrue(message = "STORAGE_BUCKET, STORAGE_ACCESS_KEY and STORAGE_SECRET_KEY must be set when "
				+ "STORAGE_TYPE is 's3'")
		public boolean isS3CompleteWhenNeeded() {
			return this.type != Type.S3 || (this.s3 != null && notBlank(this.s3.bucket())
					&& notBlank(this.s3.accessKey()) && notBlank(this.s3.secretKey()));
		}

		private static boolean notBlank(String value) {
			return value != null && !value.isBlank();
		}

	}

}
