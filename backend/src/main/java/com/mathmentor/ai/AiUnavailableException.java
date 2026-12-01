package com.mathmentor.ai;

/** The model is not configured, cannot be reached, is overloaded, or gave an unusable answer. */
public class AiUnavailableException extends RuntimeException {

	private final boolean configured;

	public AiUnavailableException(String message, Throwable cause) {
		this(message, cause, true);
	}

	private AiUnavailableException(String message, Throwable cause, boolean configured) {
		super(message, cause);
		this.configured = configured;
	}

	public static AiUnavailableException notConfigured() {
		return new AiUnavailableException("No language model is configured", null, false);
	}

	/** False when no provider is set at all, as opposed to a provider that failed. */
	public boolean isConfigured() {
		return this.configured;
	}

}
