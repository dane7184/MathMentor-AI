package com.mathmentor.tutor;

import java.util.UUID;

import com.mathmentor.common.CreatedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

@Entity
@Table(name = "chat_messages")
public class ChatMessage extends CreatedEntity {

	@Column(name = "session_id", nullable = false, updatable = false)
	private UUID sessionId;

	/** Order within the session, from 1. */
	@Column(nullable = false, updatable = false)
	private int position;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, updatable = false)
	private ChatRole role;

	@Column(nullable = false, updatable = false)
	private String content;

	protected ChatMessage() {
	}

	public ChatMessage(UUID sessionId, int position, ChatRole role, String content) {
		this.sessionId = sessionId;
		this.position = position;
		this.role = role;
		this.content = content;
	}

	public int getPosition() {
		return this.position;
	}

	public UUID getSessionId() {
		return this.sessionId;
	}

	public ChatRole getRole() {
		return this.role;
	}

	public String getContent() {
		return this.content;
	}

}
