package com.mathmentor.tutor;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SendChatMessageRequest(
		@NotBlank(message = "Message is required.") @Size(max = 4000,
				message = "Message must be at most 4000 characters.") String content) {
}
