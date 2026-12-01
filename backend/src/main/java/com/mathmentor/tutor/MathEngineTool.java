package com.mathmentor.tutor;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.mathmentor.ai.ModelTool;
import com.mathmentor.ai.ToolExecutor;
import com.mathmentor.mathengine.MathEngineClient;
import com.mathmentor.mathengine.MathEngineComputation;
import com.mathmentor.mathengine.MathEngineRejectedException;
import com.mathmentor.mathengine.MathEngineUnavailableException;
import com.mathmentor.mathengine.MathOperation;

import org.springframework.stereotype.Component;

/**
 * Gives the tutor model access to the math engine. This is how the rule "results come
 * from the engine" holds in a conversation: when the student asks something that needs a
 * calculation, the model calls this tool instead of working it out itself.
 */
@Component
public class MathEngineTool implements ToolExecutor {

	static final String NAME = "compute";

	private static final int MAX_LATEX_LENGTH = 2000;

	private final MathEngineClient mathEngine;

	public MathEngineTool(MathEngineClient mathEngine) {
		this.mathEngine = mathEngine;
	}

	public ModelTool definition() {
		List<String> operations = Arrays.stream(MathOperation.values()).map(MathOperation::wireName).toList();
		return new ModelTool(NAME,
				"""
						Computes an exact mathematical result with a symbolic math engine and checks it \
						independently. Call this whenever your answer needs a result that is not already given \
						to you: solving an equation or inequality, simplifying, expanding or factoring an \
						expression, a derivative, an antiderivative, or the value of arithmetic, a definite \
						integral, a limit or a sum. The result says whether it was verified; an error means the \
						engine could not work the problem out, with the reason.""",
				Map.of("type", "object", "properties",
						Map.of("operation",
								Map.of("type", "string", "enum", operations, "description",
										"What to do. 'evaluate' is for arithmetic, or for a derivative, integral, "
												+ "limit or sum written out in the LaTeX."),
								"latex",
								Map.of("type", "string", "description",
										"The equation or expression as LaTeX, for example 'x^2-5x+6=0' or "
												+ "'\\int_0^1 x^2\\,dx'. No surrounding delimiters."),
								"variable",
								Map.of("type", "string", "description",
										"The variable to solve for or work with. Use an empty string to let "
												+ "the engine choose, which works when there is only one.")),
						"required", List.of("operation", "latex", "variable"), "additionalProperties", false));
	}

	@Override
	public ToolOutcome execute(String toolName, Map<String, Object> input) {
		if (!NAME.equals(toolName)) {
			return ToolOutcome.failed("Unknown tool '" + toolName + "'.");
		}
		MathOperation operation = parseOperation(input.get("operation"));
		if (operation == null) {
			return ToolOutcome.failed("Unknown operation. Use one of: "
					+ Arrays.stream(MathOperation.values()).map(MathOperation::wireName).toList());
		}
		if (!(input.get("latex") instanceof String latex) || latex.isBlank()) {
			return ToolOutcome.failed("'latex' is required.");
		}
		if (latex.length() > MAX_LATEX_LENGTH) {
			return ToolOutcome.failed("'latex' is too long.");
		}
		String variable = (input.get("variable") instanceof String value && !value.isBlank()) ? value.strip() : null;

		try {
			return ToolOutcome.ok(describe(this.mathEngine.compute(operation, latex.strip(), variable)));
		}
		catch (MathEngineRejectedException ex) {
			return ToolOutcome.failed("The engine could not do this (" + ex.getCode() + "): " + ex.getMessage());
		}
		catch (MathEngineUnavailableException ex) {
			return ToolOutcome
				.failed("The math engine is not available right now. Tell the student you cannot compute this "
						+ "at the moment; do not work it out yourself.");
		}
	}

	private static MathOperation parseOperation(Object value) {
		if (value instanceof String name) {
			try {
				return MathOperation.valueOf(name.strip().toUpperCase(Locale.ROOT));
			}
			catch (IllegalArgumentException ex) {
				return null;
			}
		}
		return null;
	}

	static String describe(MathEngineComputation computation) {
		StringBuilder text = new StringBuilder();
		text.append("Problem as read (LaTeX): ").append(computation.inputLatex()).append('\n');
		text.append("Result (LaTeX): ").append(computation.resultLatex()).append('\n');
		text.append("Verified: ").append(computation.verified() ? "yes" : "NO").append(" - ")
			.append(computation.verification())
			.append('\n');
		if (computation.steps().size() > 1) {
			text.append("Steps:\n");
			int number = 1;
			for (MathEngineComputation.Step step : computation.steps()) {
				text.append(number++)
					.append(". ")
					.append(step.description())
					.append(" => ")
					.append(step.expressionLatex())
					.append('\n');
			}
		}
		return text.toString();
	}

}
