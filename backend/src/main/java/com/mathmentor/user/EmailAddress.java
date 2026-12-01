package com.mathmentor.user;

import java.util.Locale;

public final class EmailAddress {

	private EmailAddress() {
	}

	/** The form in which addresses are stored and looked up: trimmed and lower-case. */
	public static String normalize(String email) {
		return email.strip().toLowerCase(Locale.ROOT);
	}

}
