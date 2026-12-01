package com.mathmentor.practice;

import java.util.Locale;

/** The topics practice questions can be generated for. */
public enum PracticeTopic {

	LINEAR_EQUATIONS("Linear equations"), QUADRATIC_EQUATIONS("Quadratic equations"), EXPANDING("Expanding brackets"),
	FACTORING("Factoring"), DERIVATIVES("Derivatives"), INTEGRALS("Integrals");

	private final String label;

	PracticeTopic(String label) {
		this.label = label;
	}

	/** The name shown to students. */
	public String label() {
		return this.label;
	}

	/** The name the math engine's API uses. */
	public String wireName() {
		return name().toLowerCase(Locale.ROOT);
	}

}
