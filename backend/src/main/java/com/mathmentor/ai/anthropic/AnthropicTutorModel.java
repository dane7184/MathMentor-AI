package com.mathmentor.ai.anthropic;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.core.JsonValue;
import com.anthropic.errors.AnthropicException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.errors.RateLimitException;
import com.anthropic.errors.UnauthorizedException;
import com.anthropic.models.beta.messages.BetaContentBlockParam;
import com.anthropic.models.beta.messages.BetaMessage;
import com.anthropic.models.beta.messages.BetaMessageParam;
import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.BetaStopReason;
import com.anthropic.models.beta.messages.BetaTool;
import com.anthropic.models.beta.messages.BetaToolResultBlockParam;
import com.anthropic.models.beta.messages.BetaToolUseBlock;
import com.anthropic.models.beta.messages.MessageCreateParams;
import com.anthropic.models.beta.messages.StructuredMessage;
import com.anthropic.models.beta.messages.StructuredMessageCreateParams;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mathmentor.ai.AiDeclinedException;
import com.mathmentor.ai.AiUnavailableException;
import com.mathmentor.ai.ChatTurn;
import com.mathmentor.ai.ModelTool;
import com.mathmentor.ai.ToolExecutor;
import com.mathmentor.ai.ToolExecutor.ToolOutcome;
import com.mathmentor.ai.TutorModel;
import com.mathmentor.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * {@link TutorModel} backed by Claude through the official Anthropic SDK.
 * <p>
 * Requests go to the beta Messages endpoint because that is where the server-side refusal
 * fallback lives: if the safety filter declines a request, the API retries it on its
 * recommended fallback model instead of returning the refusal.
 */
public class AnthropicTutorModel implements TutorModel {

	private static final Logger log = LoggerFactory.getLogger(AnthropicTutorModel.class);

	private static final String FALLBACK_BETA = "server-side-fallback-2026-07-01";

	/** Upper bound on model turns for one reply, so a model that keeps calling tools stops. */
	private static final int MAX_TURNS = 8;

	private final AnthropicClient client;

	private final AppProperties.Ai settings;

	public AnthropicTutorModel(AppProperties.Ai settings) {
		this.settings = settings;
		AnthropicOkHttpClient.Builder builder = AnthropicOkHttpClient.builder()
			.apiKey(settings.apiKey())
			.timeout(settings.requestTimeout())
			.maxRetries(settings.maxRetries());
		if (settings.baseUrl() != null && !settings.baseUrl().isBlank()) {
			builder.baseUrl(settings.baseUrl());
		}
		this.client = builder.build();
	}

	@Override
	public <T> T generateStructured(String instructions, String input, Class<T> type) {
		// The SDK derives the JSON schema from the class and parses the reply into it.
		StructuredMessageCreateParams<T> params = request(instructions).addUserMessage(input)
			.outputConfig(type)
			.build();

		StructuredMessage<T> message = call(() -> this.client.beta().messages().create(params));
		checkStopReason(message.stopReason().orElse(null));
		try {
			return message.content()
				.stream()
				.flatMap((block) -> block.text().stream())
				.map((text) -> text.text())
				.findFirst()
				.orElseThrow(() -> new AiUnavailableException("The model returned no structured output", null));
		}
		catch (AnthropicException ex) {
			throw new AiUnavailableException("The model's structured output could not be read", ex);
		}
	}

	@Override
	public String reply(String instructions, List<ChatTurn> history, List<ModelTool> tools, ToolExecutor executor) {
		List<BetaMessageParam> messages = new ArrayList<>();
		for (ChatTurn turn : history) {
			messages.add(switch (turn.speaker()) {
				case USER -> BetaMessageParam.ofUser(turn.text());
				case TUTOR -> BetaMessageParam.ofAssistant(turn.text());
			});
		}

		for (int turn = 0; turn < MAX_TURNS; turn++) {
			MessageCreateParams.Builder builder = request(instructions).messages(messages)
				.outputConfig(BetaOutputConfig.builder()
					.effort(BetaOutputConfig.Effort.of(this.settings.effort()))
					.build());
			tools.forEach((tool) -> builder.addTool(toSdkTool(tool)));
			MessageCreateParams params = builder.build();

			BetaMessage message = call(() -> this.client.beta().messages().create(params));
			BetaStopReason stopReason = message.stopReason().orElse(null);
			checkStopReason(stopReason);

			if (!BetaStopReason.TOOL_USE.equals(stopReason)) {
				String text = message.content()
					.stream()
					.flatMap((block) -> block.text().stream())
					.map((block) -> block.text())
					.collect(Collectors.joining())
					.strip();
				if (text.isEmpty()) {
					throw new AiUnavailableException("The model returned an empty reply", null);
				}
				return text;
			}

			// Hand the model's whole turn back unchanged (it contains thinking blocks the API
			// expects to see again), followed by one result per tool call in a single message.
			messages.add(message.toParam());
			List<BetaContentBlockParam> results = new ArrayList<>();
			message.content()
				.stream()
				.flatMap((block) -> block.toolUse().stream())
				.forEach((call) -> results.add(BetaContentBlockParam.ofToolResult(runTool(call, executor))));
			messages.add(BetaMessageParam.ofUserOfContentBlockParams(results));
		}
		throw new AiUnavailableException("The model did not finish its reply within " + MAX_TURNS + " turns", null);
	}

	private MessageCreateParams.Builder request(String instructions) {
		MessageCreateParams.Builder builder = MessageCreateParams.builder()
			.model(this.settings.model())
			.maxTokens(this.settings.maxOutputTokens())
			.system(instructions);
		if (this.settings.refusalFallback()) {
			builder.addBeta(FALLBACK_BETA).fallbacksDefault();
		}
		return builder;
	}

	private static BetaTool toSdkTool(ModelTool tool) {
		BetaTool.InputSchema.Builder schema = BetaTool.InputSchema.builder();
		tool.inputSchema().forEach((key, value) -> {
			if (!"type".equals(key)) {
				schema.putAdditionalProperty(key, JsonValue.from(value));
			}
		});
		return BetaTool.builder()
			.name(tool.name())
			.description(tool.description())
			.inputSchema(schema.build())
			// The API guarantees the input matches the schema, so the executor can trust it.
			.strict(true)
			.build();
	}

	private static BetaToolResultBlockParam runTool(BetaToolUseBlock call, ToolExecutor executor) {
		ToolOutcome outcome;
		try {
			Map<String, Object> input = call._input().convert(new TypeReference<Map<String, Object>>() {
			});
			outcome = executor.execute(call.name(), (input != null) ? input : Map.of());
		}
		catch (RuntimeException ex) {
			log.warn("Tool call {} failed: {}", call.name(), ex.toString());
			outcome = ToolOutcome.failed("The tool failed unexpectedly.");
		}
		return BetaToolResultBlockParam.builder()
			.toolUseId(call.id())
			.content(outcome.content())
			.isError(outcome.error())
			.build();
	}

	private static void checkStopReason(BetaStopReason stopReason) {
		if (BetaStopReason.REFUSAL.equals(stopReason)) {
			throw new AiDeclinedException("The model declined this request");
		}
		if (BetaStopReason.MAX_TOKENS.equals(stopReason)
				|| BetaStopReason.MODEL_CONTEXT_WINDOW_EXCEEDED.equals(stopReason)) {
			throw new AiUnavailableException("The model's answer was cut off (" + stopReason + ")", null);
		}
	}

	private static <R> R call(java.util.function.Supplier<R> request) {
		try {
			return request.get();
		}
		catch (UnauthorizedException ex) {
			log.error("The Anthropic API rejected the API key. Check LLM_API_KEY.");
			throw new AiUnavailableException("The model provider rejected the credentials", ex);
		}
		catch (RateLimitException ex) {
			throw new AiUnavailableException("The model provider is rate limiting requests", ex);
		}
		catch (AnthropicServiceException ex) {
			log.warn("Anthropic API error {}: {}", ex.statusCode(), ex.getMessage());
			throw new AiUnavailableException("The model provider returned HTTP " + ex.statusCode(), ex);
		}
		catch (AnthropicException ex) {
			// Network failures, timeouts, and replies the SDK could not parse.
			throw new AiUnavailableException("The model provider could not be reached", ex);
		}
	}

}
