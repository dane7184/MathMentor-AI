package com.mathmentor.problem;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param inputLatex the problem, as LaTeX
 * @param imageId the uploaded image the problem was read from, if it came from a photo
 */
public record CreateProblemRequest(
		@NotBlank(message = "The problem is required.") @Size(max = 4000,
				message = "The problem must be at most 4000 characters.") String inputLatex,
		@Size(max = 200, message = "Title must be at most 200 characters.") String title, UUID imageId) {
}
