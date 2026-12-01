package com.mathmentor.image;

import java.util.UUID;

import com.mathmentor.common.CreatedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * A photo of a problem that a user uploaded, and what the vision model read in it. The
 * image's bytes are in object storage under {@link #getStorageKey()}.
 */
@Entity
@Table(name = "problem_images")
public class ProblemImage extends CreatedEntity {

	@Column(name = "user_id", nullable = false, updatable = false)
	private UUID userId;

	@Column(name = "storage_key", nullable = false, updatable = false)
	private String storageKey;

	@Column(name = "content_type", nullable = false, updatable = false)
	private String contentType;

	@Column(name = "size_bytes", nullable = false, updatable = false)
	private int sizeBytes;

	/** Null when the model found no mathematics in the image. */
	@Column(name = "recognized_latex", updatable = false)
	private String recognizedLatex;

	@Column(name = "recognition_note", updatable = false)
	private String recognitionNote;

	protected ProblemImage() {
	}

	public ProblemImage(UUID userId, String storageKey, String contentType, int sizeBytes, String recognizedLatex,
			String recognitionNote) {
		this.userId = userId;
		this.storageKey = storageKey;
		this.contentType = contentType;
		this.sizeBytes = sizeBytes;
		this.recognizedLatex = recognizedLatex;
		this.recognitionNote = recognitionNote;
	}

	public UUID getUserId() {
		return this.userId;
	}

	public String getStorageKey() {
		return this.storageKey;
	}

	public String getContentType() {
		return this.contentType;
	}

	public int getSizeBytes() {
		return this.sizeBytes;
	}

	public String getRecognizedLatex() {
		return this.recognizedLatex;
	}

	public String getRecognitionNote() {
		return this.recognitionNote;
	}

}
