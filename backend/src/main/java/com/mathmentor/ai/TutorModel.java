package com.mathmentor.ai;

import java.util.List;

/**
 * The language model behind the tutor. This is the provider abstraction: the rest of the
 * application depends only on this interface, and each provider (or none) implements it.
 * <p>
 * A model explains and converses. It is never the source of a mathematical result; when
 * it needs one it asks for it through a {@link ModelTool}, which the application answers
 * with the math engine.
 */
public interface TutorModel {

	/**
	 * Produces a value of the given type from instructions and input.
	 * @param type a record or class describing the JSON the model must return
	 * @throws AiUnavailableException if the model cannot be reached or is not configured
	 * @throws AiDeclinedException if the model declines to answer
	 */
	<T> T generateStructured(String instructions, String input, Class<T> type);

	/**
	 * Produces the tutor's next message in a conversation. While composing it the model may
	 * call the given tools any number of times; each call is answered by {@code executor}.
	 * @param history the conversation so far, oldest first, ending with the user's message
	 * @throws AiUnavailableException if the model cannot be reached or is not configured
	 * @throws AiDeclinedException if the model declines to answer
	 */
	String reply(String instructions, List<ChatTurn> history, List<ModelTool> tools, ToolExecutor executor);

}
