package com.mathmentor.solution;

import com.mathmentor.mathengine.MathOperation;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * @param operation what to do with the problem
 * @param variable the variable to solve for or work with; needed only when the problem
 * has several and none of them is x
 */
public record CreateSolutionRequest(@NotNull(message = "Operation is required.") MathOperation operation,
		@Pattern(regexp = "^[A-Za-z]{1,10}(_\\{?[A-Za-z0-9]{1,8}\\}?)?$",
				message = "Variable must be a letter or a Greek letter name, optionally with a subscript.") String variable) {
}
