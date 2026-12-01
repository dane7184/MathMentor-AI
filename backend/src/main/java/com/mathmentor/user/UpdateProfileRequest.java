package com.mathmentor.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
		@NotBlank(message = "Display name is required.") @Size(max = 80,
				message = "Display name must be at most 80 characters.") String displayName) {
}
