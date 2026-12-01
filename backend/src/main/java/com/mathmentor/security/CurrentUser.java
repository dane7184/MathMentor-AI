package com.mathmentor.security;

import java.util.UUID;

import org.springframework.security.oauth2.jwt.Jwt;

public final class CurrentUser {

	private CurrentUser() {
	}

	/** The id of the account an access token was issued to (its {@code sub} claim). */
	public static UUID id(Jwt jwt) {
		return UUID.fromString(jwt.getSubject());
	}

}
