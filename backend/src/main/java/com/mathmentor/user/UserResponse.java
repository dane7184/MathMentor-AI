package com.mathmentor.user;

import java.time.Instant;
import java.util.UUID;

/**
 * @param emailVerification whether the user has confirmed their address
 */
public record UserResponse(UUID id, String email, String displayName, Role role,
		EmailVerification emailVerification, Instant createdAt) {

	public enum EmailVerification {

		/** The user followed the link sent to the address. */
		VERIFIED,
		/** A link was sent and has not been followed. */
		PENDING,
		/** This server sends no e-mail, so addresses cannot be confirmed. */
		UNAVAILABLE

	}

	/**
	 * @param mailEnabled whether this server can send e-mail
	 */
	public static UserResponse from(User user, boolean mailEnabled) {
		EmailVerification verification = user.isEmailVerified() ? EmailVerification.VERIFIED
				: mailEnabled ? EmailVerification.PENDING : EmailVerification.UNAVAILABLE;
		return new UserResponse(user.getId(), user.getEmail(), user.getDisplayName(), user.getRole(), verification,
				user.getCreatedAt());
	}

}
