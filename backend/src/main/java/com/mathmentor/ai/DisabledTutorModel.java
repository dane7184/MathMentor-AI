package com.mathmentor.ai;

import java.util.List;

/** Used when no provider is configured: every request reports that the tutor is off. */
public class DisabledTutorModel implements TutorModel {

	@Override
	public <T> T generateStructured(String instructions, String input, Class<T> type) {
		throw AiUnavailableException.notConfigured();
	}

	@Override
	public String reply(String instructions, List<ChatTurn> history, List<ModelTool> tools, ToolExecutor executor) {
		throw AiUnavailableException.notConfigured();
	}

}
