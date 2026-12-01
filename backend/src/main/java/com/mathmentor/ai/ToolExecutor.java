package com.mathmentor.ai;

import java.util.Map;

/** Answers the model's tool calls. Must not throw: report a failure as an error outcome. */
@FunctionalInterface
public interface ToolExecutor {

	ToolOutcome execute(String toolName, Map<String, Object> input);

	/**
	 * @param content what the model is told
	 * @param error true if the call failed, so the model can explain or try differently
	 */
	record ToolOutcome(String content, boolean error) {

		public static ToolOutcome ok(String content) {
			return new ToolOutcome(content, false);
		}

		public static ToolOutcome failed(String content) {
			return new ToolOutcome(content, true);
		}

	}

}
