package com.mathmentor.mathengine;

import java.util.Locale;

/** The operations the math engine can perform on a problem. */
public enum MathOperation {

	SOLVE, SIMPLIFY, EXPAND, FACTOR, DIFFERENTIATE, INTEGRATE, EVALUATE;

	/** The name the engine's API uses. */
	public String wireName() {
		return name().toLowerCase(Locale.ROOT);
	}

}
