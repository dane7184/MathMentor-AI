package com.mathmentor.practice;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AttemptRequest(
		@NotBlank(message = "Answer is required.") @Size(max = 2000,
				message = "Answer must be at most 2000 characters.") String answerLatex) {
}
