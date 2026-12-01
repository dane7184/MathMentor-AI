package com.mathmentor.practice;

import com.mathmentor.common.CreatedEntity;
import com.mathmentor.mathengine.MathOperation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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

	/** The operation the question asks for; decides how an answer is checked. */
	@Enumerated(EnumType.STRING)
	@Column(nullable = false, updatable = false)
	private MathOperation operation;

	@Column(nullable = false, updatable = false)
	private String variable;

	/** What the student is asked to do, as a sentence. */
	@Column(nullable = false, updatable = false)
	private String instruction;

	/** The expected answer, computed by the math engine. Never sent to the client before an attempt. */
	@Column(name = "answer_latex", nullable = false)
	private String answerLatex;

	protected PracticeQuestion() {
	}

	PracticeQuestion(PracticeSet practiceSet, int position, MathOperation operation, String variable,
			String instruction, String questionLatex, String answerLatex) {
		this.practiceSet = practiceSet;
		this.position = position;
		this.operation = operation;
		this.variable = variable;
		this.instruction = instruction;
		this.questionLatex = questionLatex;
		this.answerLatex = answerLatex;
	}

	public MathOperation getOperation() {
		return this.operation;
	}

	public String getVariable() {
		return this.variable;
	}

	public String getInstruction() {
		return this.instruction;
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
