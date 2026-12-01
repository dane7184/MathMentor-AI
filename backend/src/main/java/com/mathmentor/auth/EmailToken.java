package com.mathmentor.auth;

import java.time.Instant;
import java.util.UUID;

import com.mathmentor.common.CreatedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

/**
 * A single-use token sent to a user's e-mail address. Only the SHA-256 hash of the token
 * is stored.
 */
@Entity
@Table(name = "email_tokens")
public class EmailToken extends CreatedEntity {

	public enum Purpose {

		PASSWORD_RESET, EMAIL_VERIFICATION

	}

	@Column(name = "user_id", nullable = false, updatable = false)
	private UUID userId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, updatable = false)
	private Purpose purpose;

	@Column(name = "token_hash", nullable = false, updatable = false)
	private String tokenHash;

	@Column(name = "expires_at", nullable = false, updatable = false)
	private Instant expiresAt;

	@Column(name = "used_at")
	private Instant usedAt;

	protected EmailToken() {
	}

	public EmailToken(UUID userId, Purpose purpose, String tokenHash, Instant expiresAt) {
		this.userId = userId;
		this.purpose = purpose;
		this.tokenHash = tokenHash;
		this.expiresAt = expiresAt;
	}

	public UUID getUserId() {
		return this.userId;
	}

	public Purpose getPurpose() {
		return this.purpose;
	}

	public boolean isUsed() {
		return this.usedAt != null;
	}

	public boolean isExpired(Instant now) {
		return !this.expiresAt.isAfter(now);
	}

}
