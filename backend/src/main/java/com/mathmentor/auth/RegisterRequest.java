package com.mathmentor.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
		@NotBlank(message = "E-mail is required.") @Email(message = "Enter a valid e-mail address.") @Size(max = 254,
				message = "E-mail must be at most 254 characters.") String email,
		@NotBlank(message = "Password is required.") @Size(min = 8, max = 72,
				message = "Password must be between 8 and 72 characters.") String password,
		@NotBlank(message = "Display name is required.") @Size(max = 80,
				message = "Display name must be at most 80 characters.") String displayName) {
}
