package com.mathmentor.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PasswordResetRequest(@NotBlank(message = "E-mail is required.") @Size(max = 254,
		message = "E-mail must be at most 254 characters.") String email) {
}
