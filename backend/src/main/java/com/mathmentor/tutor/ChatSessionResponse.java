package com.mathmentor.tutor;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;

/** @param messages the conversation, oldest first; present only when one session is read */
public record ChatSessionResponse(UUID id, UUID problemId, String title, Instant createdAt,
		@JsonInclude(JsonInclude.Include.NON_NULL) List<ChatMessageResponse> messages) {

	public record ChatMessageResponse(UUID id, ChatRole role, String content, Instant createdAt) {

		public static ChatMessageResponse from(ChatMessage message) {
			return new ChatMessageResponse(message.getId(), message.getRole(), message.getContent(),
					message.getCreatedAt());
		}

	}

	/** The user's message as stored and the tutor's answer to it. */
	public record Exchange(ChatMessageResponse userMessage, ChatMessageResponse tutorMessage) {
	}

	public static ChatSessionResponse summary(ChatSession session) {
		return new ChatSessionResponse(session.getId(), session.getProblemId(), session.getTitle(),
				session.getCreatedAt(), null);
	}

	public static ChatSessionResponse detail(ChatSession session, List<ChatMessage> messages) {
		return new ChatSessionResponse(session.getId(), session.getProblemId(), session.getTitle(),
				session.getCreatedAt(), messages.stream().map(ChatMessageResponse::from).toList());
	}

}
