package com.mathmentor.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param token the token from the link that was e-mailed
 * @param password the new password
 */
public record PasswordResetConfirmation(@NotBlank(message = "The link is incomplete.") String token,
		@NotBlank(message = "Password is required.") @Size(min = 8, max = 72,
				message = "Password must be between 8 and 72 characters.") String password) {
}
