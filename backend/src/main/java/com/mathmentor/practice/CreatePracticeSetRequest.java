package com.mathmentor.practice;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** @param count how many questions; 5 if omitted */
public record CreatePracticeSetRequest(@NotNull(message = "Topic is required.") PracticeTopic topic,
		@NotNull(message = "Difficulty is required.") Difficulty difficulty,
		@Min(value = 1, message = "Ask for at least 1 question.") @Max(value = 10,
				message = "Ask for at most 10 questions.") Integer count) {

	public int countOrDefault() {
		return (this.count != null) ? this.count : 5;
	}

}
