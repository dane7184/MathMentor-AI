package com.mathmentor.tutor;

import java.util.UUID;

import com.mathmentor.common.AuditedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** A conversation between a user and the tutor, optionally about one problem. */
@Entity
@Table(name = "chat_sessions")
public class ChatSession extends AuditedEntity {

	@Column(name = "user_id", nullable = false, updatable = false)
	private UUID userId;

	/** Null for a general conversation, or after the problem was deleted. */
	@Column(name = "problem_id")
	private UUID problemId;

	private String title;

	protected ChatSession() {
	}

	public ChatSession(UUID userId, UUID problemId, String title) {
		this.userId = userId;
		this.problemId = problemId;
		this.title = title;
	}

	public void setTitle(String title) {
		this.title = title;
	}

	public UUID getUserId() {
		return this.userId;
	}

	public UUID getProblemId() {
		return this.problemId;
	}

	public String getTitle() {
		return this.title;
	}

}
