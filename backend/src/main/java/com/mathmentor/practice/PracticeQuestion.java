package com.mathmentor.practice;

import com.mathmentor.common.CreatedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** One question of a practice set. Created through {@link PracticeSet#addQuestion}. */
@Entity
@Table(name = "practice_questions")
public class PracticeQuestion extends CreatedEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "practice_set_id", nullable = false, updatable = false)
	private PracticeSet practiceSet;

	@Column(nullable = false, updatable = false)
	private int position;

	@Column(name = "question_latex", nullable = false)
	private String questionLatex;

	/** The expected answer, computed by the math engine. Never sent to the client before an attempt. */
	@Column(name = "answer_latex", nullable = false)
	private String answerLatex;

	protected PracticeQuestion() {
	}

	PracticeQuestion(PracticeSet practiceSet, int position, String questionLatex, String answerLatex) {
		this.practiceSet = practiceSet;
		this.position = position;
		this.questionLatex = questionLatex;
		this.answerLatex = answerLatex;
	}

	public int getPosition() {
		return this.position;
	}

	public String getQuestionLatex() {
		return this.questionLatex;
	}

	public String getAnswerLatex() {
		return this.answerLatex;
	}

}
