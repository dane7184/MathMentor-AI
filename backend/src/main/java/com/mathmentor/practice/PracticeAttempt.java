package com.mathmentor.practice;

import java.util.UUID;

import com.mathmentor.common.CreatedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** An answer a user gave to a practice question, and whether the math engine accepted it. */
@Entity
@Table(name = "practice_attempts")
public class PracticeAttempt extends CreatedEntity {

	@Column(name = "question_id", nullable = false, updatable = false)
	private UUID questionId;

	@Column(name = "user_id", nullable = false, updatable = false)
	private UUID userId;

	@Column(name = "answer_latex", nullable = false, updatable = false)
	private String answerLatex;

	@Column(nullable = false, updatable = false)
	private boolean correct;

	protected PracticeAttempt() {
	}

	public PracticeAttempt(UUID questionId, UUID userId, String answerLatex, boolean correct) {
		this.questionId = questionId;
		this.userId = userId;
		this.answerLatex = answerLatex;
		this.correct = correct;
	}

	public UUID getQuestionId() {
		return this.questionId;
	}

	public UUID getUserId() {
		return this.userId;
	}

	public String getAnswerLatex() {
		return this.answerLatex;
	}

	public boolean isCorrect() {
		return this.correct;
	}

}
