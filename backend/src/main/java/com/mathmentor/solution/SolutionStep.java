package com.mathmentor.solution;

import com.mathmentor.common.CreatedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** One step of a solution: the expression reached and why. Created through {@link Solution#addStep}. */
@Entity
@Table(name = "solution_steps")
public class SolutionStep extends CreatedEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "solution_id", nullable = false, updatable = false)
	private Solution solution;

	@Column(name = "step_number", nullable = false, updatable = false)
	private int stepNumber;

	@Column(name = "expression_latex", nullable = false)
	private String expressionLatex;

	private String explanation;

	/** True once the math engine has confirmed this step follows from the previous one. */
	@Column(nullable = false)
	private boolean verified;

	protected SolutionStep() {
	}

	SolutionStep(Solution solution, int stepNumber, String expressionLatex, String explanation, boolean verified) {
		this.solution = solution;
		this.stepNumber = stepNumber;
		this.expressionLatex = expressionLatex;
		this.explanation = explanation;
		this.verified = verified;
	}

	public int getStepNumber() {
		return this.stepNumber;
	}

	public String getExpressionLatex() {
		return this.expressionLatex;
	}

	public String getExplanation() {
		return this.explanation;
	}

	public boolean isVerified() {
		return this.verified;
	}

}
