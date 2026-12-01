package com.mathmentor.ai.anthropic;

import java.util.function.Supplier;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.errors.AnthropicException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.errors.RateLimitException;
import com.anthropic.errors.UnauthorizedException;
import com.anthropic.models.beta.messages.BetaStopReason;
import com.mathmentor.ai.AiDeclinedException;
import com.mathmentor.ai.AiUnavailableException;
import com.mathmentor.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** What every Anthropic-backed model shares: the client, and how failures are reported. */
final class AnthropicSupport {

	private static final Logger log = LoggerFactory.getLogger(AnthropicSupport.class);

	/**
	 * Opts a request into the server-side refusal fallback: if the safety filter declines
	 * it, the API retries on its recommended fallback model instead of returning the refusal.
	 */
	static final String FALLBACK_BETA = "server-side-fallback-2026-07-01";

	private AnthropicSupport() {
	}

	static AnthropicClient client(AppProperties.Ai settings) {
		AnthropicOkHttpClient.Builder builder = AnthropicOkHttpClient.builder()
			.apiKey(settings.apiKey())
			.timeout(settings.requestTimeout())
			.maxRetries(settings.maxRetries());
		if (settings.baseUrl() != null && !settings.baseUrl().isBlank()) {
			builder.baseUrl(settings.baseUrl());
		}
		return builder.build();
	}

	/** Check this before reading a reply's content: a refusal has none. */
	static void checkStopReason(BetaStopReason stopReason) {
		if (BetaStopReason.REFUSAL.equals(stopReason)) {
			throw new AiDeclinedException("The model declined this request");
		}
		if (BetaStopReason.MAX_TOKENS.equals(stopReason)
				|| BetaStopReason.MODEL_CONTEXT_WINDOW_EXCEEDED.equals(stopReason)) {
			throw new AiUnavailableException("The model's answer was cut off (" + stopReason + ")", null);
		}
	}

	static <R> R call(Supplier<R> request) {
		try {
			return request.get();
		}
		catch (UnauthorizedException ex) {
			log.error("The Anthropic API rejected the API key. Check LLM_API_KEY.");
			throw new AiUnavailableException("The model provider rejected the credentials", ex);
		}
		catch (RateLimitException ex) {
			throw new AiUnavailableException("The model provider is rate limiting requests", ex);
		}
		catch (AnthropicServiceException ex) {
			log.warn("Anthropic API error {}: {}", ex.statusCode(), ex.getMessage());
			throw new AiUnavailableException("The model provider returned HTTP " + ex.statusCode(), ex);
		}
		catch (AnthropicException ex) {
			// Network failures, timeouts, and replies the SDK could not parse.
			throw new AiUnavailableException("The model provider could not be reached", ex);
		}
	}

}
