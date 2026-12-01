package com.mathmentor.tutor;

import java.util.UUID;

import jakarta.validation.constraints.Size;

/**
 * @param problemId the problem the conversation is about, or null for a general one
 * @param title optional; without it the first message becomes the title
 */
public record CreateChatSessionRequest(UUID problemId,
		@Size(max = 120, message = "Title must be at most 120 characters.") String title) {
}
