package com.mathmentor.tutor;

import java.util.List;
import java.util.Map;

import com.mathmentor.ai.ToolExecutor.ToolOutcome;
import com.mathmentor.mathengine.MathEngineClient;
import com.mathmentor.mathengine.MathEngineComputation;
import com.mathmentor.mathengine.MathEngineRejectedException;
import com.mathmentor.mathengine.MathEngineUnavailableException;
import com.mathmentor.mathengine.MathOperation;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class MathEngineToolTest {

	private final MathEngineClient mathEngine = mock(MathEngineClient.class);

	private final MathEngineTool tool = new MathEngineTool(this.mathEngine);

	@Test
	void definitionListsEveryOperationAndIsAStrictObjectSchema() {
		Map<String, Object> schema = this.tool.definition().inputSchema();

		assertThat(this.tool.definition().name()).isEqualTo("compute");
		assertThat(schema).containsEntry("type", "object").containsEntry("additionalProperties", false);
		assertThat(schema.get("required")).isEqualTo(List.of("operation", "latex", "variable"));
		@SuppressWarnings("unchecked")
		Map<String, Map<String, Object>> properties = (Map<String, Map<String, Object>>) schema.get("properties");
		assertThat(properties.get("operation").get("enum"))
			.isEqualTo(List.of("solve", "simplify", "expand", "factor", "differentiate", "integrate", "evaluate"));
	}

	@Test
	void passesTheCallToTheEngineAndReportsTheResultWithItsVerification() {
		given(this.mathEngine.compute(MathOperation.SOLVE, "2x+5=15", null))
			.willReturn(new MathEngineComputation("solve", "2 x + 5 = 15", "x", "x = 5", true, "Substituted back in.",
					List.of(new MathEngineComputation.Step("Subtract 5.", "2 x = 10", true),
							new MathEngineComputation.Step("Divide by 2.", "x = 5", true))));

		ToolOutcome outcome = this.tool.execute("compute",
				Map.of("operation", "solve", "latex", "  2x+5=15 ", "variable", ""));

		assertThat(outcome.error()).isFalse();
		assertThat(outcome.content()).contains("Result (LaTeX): x = 5")
			.contains("Verified: yes - Substituted back in.")
			.contains("1. Subtract 5. => 2 x = 10")
			.contains("2. Divide by 2. => x = 5");
	}

	@Test
	void tellsTheModelWhenAResultIsNotVerified() {
		given(this.mathEngine.compute(any(), any(), any())).willReturn(new MathEngineComputation("evaluate", "s", null,
				"\\frac{\\pi^{2}}{6}", false, "Too many terms to check.", List.of()));

		ToolOutcome outcome = this.tool.execute("compute",
				Map.of("operation", "evaluate", "latex", "\\sum_{n=1}^{\\infty}\\frac{1}{n^2}", "variable", ""));

		assertThat(outcome.content()).contains("Verified: NO - Too many terms to check.");
	}

	@Test
	void passesAChosenVariable() {
		given(this.mathEngine.compute(MathOperation.SOLVE, "a+b=3", "b"))
			.willReturn(new MathEngineComputation("solve", "a + b = 3", "b", "b = 3 - a", true, "ok", List.of()));

		assertThat(this.tool.execute("compute", Map.of("operation", "SOLVE", "latex", "a+b=3", "variable", " b "))
			.content()).contains("b = 3 - a");
	}

	@Test
	void reportsEngineRejectionsAndOutagesAsErrorsTheModelCanExplain() {
		given(this.mathEngine.compute(any(), any(), any()))
			.willThrow(new MathEngineRejectedException("NOT_AN_EQUATION", "There is nothing to solve."));
		ToolOutcome rejected = this.tool.execute("compute",
				Map.of("operation", "solve", "latex", "x+1", "variable", ""));
		assertThat(rejected.error()).isTrue();
		assertThat(rejected.content()).contains("NOT_AN_EQUATION").contains("There is nothing to solve.");

		// willThrow(..).given(..) re-stubs without invoking the stub that already throws.
		willThrow(new MathEngineUnavailableException("connection refused", null)).given(this.mathEngine)
			.compute(any(), any(), any());
		ToolOutcome down = this.tool.execute("compute", Map.of("operation", "solve", "latex", "x=1", "variable", ""));
		assertThat(down.error()).isTrue();
		assertThat(down.content()).contains("do not work it out yourself").doesNotContain("connection refused");
	}

	@Test
	void rejectsMalformedCallsWithoutCallingTheEngine() {
		assertThat(this.tool.execute("other", Map.of()).error()).isTrue();
		assertThat(this.tool.execute("compute", Map.of("operation", "destroy", "latex", "x")).error()).isTrue();
		assertThat(this.tool.execute("compute", Map.of("latex", "x")).error()).isTrue();
		assertThat(this.tool.execute("compute", Map.of("operation", "solve")).error()).isTrue();
		assertThat(this.tool.execute("compute", Map.of("operation", "solve", "latex", " ")).error()).isTrue();
		assertThat(this.tool.execute("compute", Map.of("operation", "solve", "latex", "x".repeat(2001))).error())
			.isTrue();

		verifyNoInteractions(this.mathEngine);
	}

}
