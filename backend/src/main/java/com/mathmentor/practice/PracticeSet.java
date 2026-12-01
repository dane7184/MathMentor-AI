package com.mathmentor.practice;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.mathmentor.common.AuditedEntity;
import com.mathmentor.mathengine.MathOperation;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

/** A set of practice questions on one topic, generated for a user. It owns its questions. */
@Entity
@Table(name = "practice_sets")
public class PracticeSet extends AuditedEntity {

	@Column(name = "user_id", nullable = false, updatable = false)
	private UUID userId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, updatable = false)
	private PracticeTopic topic;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private Difficulty difficulty;

	@OneToMany(mappedBy = "practiceSet", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("position ASC")
	private List<PracticeQuestion> questions = new ArrayList<>();

	protected PracticeSet() {
	}

	public PracticeSet(UUID userId, PracticeTopic topic, Difficulty difficulty) {
		this.userId = userId;
		this.topic = topic;
		this.difficulty = difficulty;
	}

	/** Appends a question, placing it after the existing ones. */
	public PracticeQuestion addQuestion(MathOperation operation, String variable, String instruction,
			String questionLatex, String answerLatex) {
		PracticeQuestion question = new PracticeQuestion(this, this.questions.size() + 1, operation, variable,
				instruction, questionLatex, answerLatex);
		this.questions.add(question);
		return question;
	}

	public List<PracticeQuestion> getQuestions() {
		return List.copyOf(this.questions);
	}

	public UUID getUserId() {
		return this.userId;
	}

	public PracticeTopic getTopic() {
		return this.topic;
	}

	public Difficulty getDifficulty() {
		return this.difficulty;
	}

}
