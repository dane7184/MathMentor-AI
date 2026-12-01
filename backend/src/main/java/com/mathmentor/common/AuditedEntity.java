package com.mathmentor.common;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;

import org.springframework.data.annotation.LastModifiedDate;

/** Base for rows that can change: adds the time of the last update. */
@MappedSuperclass
public abstract class AuditedEntity extends CreatedEntity {

	@LastModifiedDate
	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	public Instant getUpdatedAt() {
		return this.updatedAt;
	}

}
