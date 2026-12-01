package com.mathmentor.practice;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.mathmentor.common.AuditedEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

/**
 * A set of practice questions on one topic, generated for a user. It owns its questions.
 * Practice arrives in Phase 7; nothing writes these yet.
 */
@Entity
@Table(name = "practice_sets")
public class PracticeSet extends AuditedEntity {

	@Column(name = "user_id", nullable = false, updatable = false)
	private UUID userId;

	@Column(nullable = false)
	private String topic;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private Difficulty difficulty;

	@OneToMany(mappedBy = "practiceSet", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("position ASC")
	private List<PracticeQuestion> questions = new ArrayList<>();

	protected PracticeSet() {
	}

	public PracticeSet(UUID userId, String topic, Difficulty difficulty) {
		this.userId = userId;
		this.topic = topic;
		this.difficulty = difficulty;
	}

	/** Appends a question, placing it after the existing ones. */
	public PracticeQuestion addQuestion(String questionLatex, String answerLatex) {
		PracticeQuestion question = new PracticeQuestion(this, this.questions.size() + 1, questionLatex, answerLatex);
		this.questions.add(question);
		return question;
	}

	public List<PracticeQuestion> getQuestions() {
		return List.copyOf(this.questions);
	}

	public UUID getUserId() {
		return this.userId;
	}

	public String getTopic() {
		return this.topic;
	}

	public Difficulty getDifficulty() {
		return this.difficulty;
	}

}
