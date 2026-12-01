package com.mathmentor.mathengine;

/** The engine could not be reached, is busy, or failed. Trying again later may work. */
public class MathEngineUnavailableException extends RuntimeException {

	public MathEngineUnavailableException(String message, Throwable cause) {
		super(message, cause);
	}

}
