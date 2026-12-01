package com.mathmentor.ai;

/** The model, or its provider's safety filter, declined to answer this request. */
public class AiDeclinedException extends RuntimeException {

	public AiDeclinedException(String message) {
		super(message);
	}

}
