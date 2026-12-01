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
 * The worked solution of a problem. It owns its steps: they are saved and deleted with
 * it. Solutions are produced by the math engine from Phase 4; nothing writes them yet.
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

	@Column(name = "final_answer_latex")
	private String finalAnswerLatex;

	/** True once the math engine has checked the final answer. */
	@Column(nullable = false)
	private boolean verified;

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
	public SolutionStep addStep(String expressionLatex, String explanation, boolean verified) {
		SolutionStep step = new SolutionStep(this, this.steps.size() + 1, expressionLatex, explanation, verified);
		this.steps.add(step);
		return step;
	}

	public void complete(String finalAnswerLatex, boolean verified, List<String> concepts) {
		this.status = SolutionStatus.COMPLETED;
		this.finalAnswerLatex = finalAnswerLatex;
		this.verified = verified;
		this.concepts = new ArrayList<>(concepts);
		this.errorMessage = null;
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
