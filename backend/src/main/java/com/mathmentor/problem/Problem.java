package com.mathmentor.problem;

import java.util.UUID;

import com.mathmentor.common.AuditedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

/** A mathematics problem a user entered, as LaTeX. */
@Entity
@Table(name = "problems")
public class Problem extends AuditedEntity {

	@Column(name = "user_id", nullable = false, updatable = false)
	private UUID userId;

	private String title;

	@Column(name = "input_latex", nullable = false)
	private String inputLatex;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private ProblemSource source = ProblemSource.TYPED;

	/** The area of mathematics, as named by the tutor; null until a solution is explained. */
	private String topic;

	protected Problem() {
	}

	public Problem(UUID userId, String title, String inputLatex) {
		this.userId = userId;
		this.title = title;
		this.inputLatex = inputLatex;
	}

	public UUID getUserId() {
		return this.userId;
	}

	public String getTitle() {
		return this.title;
	}

	public String getInputLatex() {
		return this.inputLatex;
	}

	public ProblemSource getSource() {
		return this.source;
	}

	public String getTopic() {
		return this.topic;
	}

	public void setTopic(String topic) {
		this.topic = topic;
	}

}
