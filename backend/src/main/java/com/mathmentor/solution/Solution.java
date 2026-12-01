package com.mathmentor.solution;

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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * The result of one math-engine operation on a problem. It owns its steps: they are saved
 * and deleted with it.
 */
@Entity
@Table(name = "solutions")
public class Solution extends AuditedEntity {

	@Column(name = "problem_id", nullable = false, updatable = false)
	private UUID problemId;

	/** What was asked of the engine, for example SOLVE or DIFFERENTIATE. */
	@Column(nullable = false, updatable = false)
	private String operation;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private SolutionStatus status = SolutionStatus.PENDING;

	/** The problem as the engine read it. */
	@Column(name = "input_latex")
	private String inputLatex;

	/** The variable solved for or worked with; null when the operation has none. */
	private String variable;

	@Column(name = "final_answer_latex")
	private String finalAnswerLatex;

	/** True if the engine confirmed the answer with an independent check. */
	@Column(nullable = false)
	private boolean verified;

	/** How the answer was checked, or why it could not be. */
	@Column(name = "verification_detail")
	private String verificationDetail;

	/** Names of the concepts the solution uses, stored as a JSON array. */
	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false, columnDefinition = "jsonb")
	private List<String> concepts = new ArrayList<>();

	@Column(name = "error_message")
	private String errorMessage;

	@OneToMany(mappedBy = "solution", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("stepNumber ASC")
	private List<SolutionStep> steps = new ArrayList<>();

	protected Solution() {
	}

	public Solution(UUID problemId, String operation) {
		this.problemId = problemId;
		this.operation = operation;
	}

	/** Appends a step, numbering it after the existing ones. */
	public SolutionStep addStep(String description, String expressionLatex, boolean verified) {
		SolutionStep step = new SolutionStep(this, this.steps.size() + 1, description, expressionLatex, verified);
		this.steps.add(step);
		return step;
	}

	public void complete(String inputLatex, String variable, String finalAnswerLatex, boolean verified,
			String verificationDetail) {
		this.status = SolutionStatus.COMPLETED;
		this.inputLatex = inputLatex;
		this.variable = variable;
		this.finalAnswerLatex = finalAnswerLatex;
		this.verified = verified;
		this.verificationDetail = verificationDetail;
		this.errorMessage = null;
	}

	/** Records the concepts the solution uses, as named by the tutor. */
	public void setConcepts(List<String> concepts) {
		this.concepts = new ArrayList<>(concepts);
	}

	/**
	 * Attaches the tutor's explanation to each step, by step number. Steps without an
	 * entry keep what they had. Only explanations change: the mathematics of a step is
	 * the engine's and cannot be edited.
	 */
	public void explainSteps(java.util.Map<Integer, String> explanations) {
		for (SolutionStep step : this.steps) {
			String explanation = explanations.get(step.getStepNumber());
			if (explanation != null) {
				step.setExplanation(explanation);
			}
		}
	}

	public String getInputLatex() {
		return this.inputLatex;
	}

	public String getVariable() {
		return this.variable;
	}

	public String getVerificationDetail() {
		return this.verificationDetail;
	}

	public void fail(String errorMessage) {
		this.status = SolutionStatus.FAILED;
		this.errorMessage = errorMessage;
	}

	public List<SolutionStep> getSteps() {
		return List.copyOf(this.steps);
	}

	public List<String> getConcepts() {
		return List.copyOf(this.concepts);
	}

	public UUID getProblemId() {
		return this.problemId;
	}

	public String getOperation() {
		return this.operation;
	}

	public SolutionStatus getStatus() {
		return this.status;
	}

	public String getFinalAnswerLatex() {
		return this.finalAnswerLatex;
	}

	public boolean isVerified() {
		return this.verified;
	}

	public String getErrorMessage() {
		return this.errorMessage;
	}

}
