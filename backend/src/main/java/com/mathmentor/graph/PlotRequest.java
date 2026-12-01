package com.mathmentor.graph;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param latex an expression in one variable
 * @param xMin left end of the range; -10 if omitted
 * @param xMax right end of the range; 10 if omitted
 * @param points how many points to sample; 300 if omitted
 */
public record PlotRequest(
		@NotBlank(message = "The expression is required.") @Size(max = 4000,
				message = "The expression must be at most 4000 characters.") String latex,
		Double xMin, Double xMax, @Min(value = 2, message = "Ask for at least 2 points.") @Max(value = 1000,
				message = "Ask for at most 1000 points.") Integer points) {
}
