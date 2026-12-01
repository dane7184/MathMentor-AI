package com.mathmentor.mathengine;

/**
 * The engine understood the request but cannot work the problem out: the input is
 * incomplete or unsupported, does not fit the operation, or took too long. The code and
 * message come from the engine and are meant for the user.
 */
public class MathEngineRejectedException extends RuntimeException {

	private final String code;

	public MathEngineRejectedException(String code, String message) {
		super(message);
		this.code = code;
	}

	public String getCode() {
		return this.code;
	}

}
