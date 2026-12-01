package com.mathmentor.ai.anthropic;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;

import com.jayway.jsonpath.JsonPath;
import com.mathmentor.ai.AiDeclinedException;
import com.mathmentor.ai.AiUnavailableException;
import com.mathmentor.ai.ChatTurn;
import com.mathmentor.ai.ModelTool;
import com.mathmentor.ai.ToolExecutor.ToolOutcome;
import com.mathmentor.config.AppProperties;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Runs the real Anthropic SDK against a local HTTP server that plays the Messages API, to
 * check what is sent and how each kind of reply is handled. No request leaves the machine.
 */
class AnthropicTutorModelTest {

	private static final ModelTool COMPUTE = new ModelTool("compute", "Computes a result.",
			Map.of("type", "object", "properties", Map.of("latex", Map.of("type", "string")), "required",
					List.of("latex"), "additionalProperties", false));

	record Answer(String topic, List<String> concepts) {
	}

	private record Canned(int status, String body) {
	}

	private HttpServer server;

	private final Deque<Canned> responses = new ArrayDeque<>();

	private final List<String> requestBodies = new ArrayList<>();

	private final List<String> betaHeaders = new ArrayList<>();

	private final List<String> authorization = new ArrayList<>();

	@BeforeEach
	void startServer() throws IOException {
		this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		this.server.createContext("/v1/messages", (exchange) -> {
			this.requestBodies.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
			this.betaHeaders.add(String.join(",", exchange.getRequestHeaders().getOrDefault("anthropic-beta", List.of())));
			this.authorization.add(exchange.getRequestHeaders().getFirst("Authorization"));
			Canned canned = this.responses.isEmpty() ? new Canned(500, "{}") : this.responses.poll();
			byte[] body = canned.body().getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().add("Content-Type", "application/json");
			exchange.sendResponseHeaders(canned.status(), body.length);
			exchange.getResponseBody().write(body);
			exchange.close();
		});
		this.server.start();
	}

	@AfterEach
	void stopServer() {
		this.server.stop(0);
	}

	private AnthropicTutorModel model(boolean refusalFallback) {
		return new AnthropicTutorModel(new AppProperties.Ai(AppProperties.Ai.Provider.ANTHROPIC, "sk-ant-api03-test-key",
				"claude-opus-5-5", null, "low", 4000, Duration.ofSeconds(10), 0, refusalFallback,
				"http://127.0.0.1:" + this.server.getAddress().getPort()));
	}

	private void respond(String stopReason, String contentJson) {
		this.responses.add(new Canned(200, """
				{"id": "msg_test", "type": "message", "role": "assistant", "model": "claude-opus-5-5",
				 "content": %s, "stop_reason": "%s", "stop_sequence": null,
				 "usage": {"input_tokens": 10, "output_tokens": 5}}""".formatted(contentJson, stopReason)));
	}

	private <T> T sent(int request, String path) {
		return JsonPath.read(this.requestBodies.get(request), path);
	}

	@Test
	void replySendsInstructionsHistoryAndToolsAndReturnsTheText() {
		respond("end_turn", """
				[{"type": "thinking", "thinking": "", "signature": "sig"},
				 {"type": "text", "text": "  Try subtracting 5 from both sides.  "}]""");

		String reply = model(true).reply("Be a tutor.",
				List.of(ChatTurn.user("How do I start?"), ChatTurn.tutor("What is the equation?"),
						ChatTurn.user("2x+5=15")),
				List.of(COMPUTE), (name, input) -> ToolOutcome.ok("unused"));

		assertThat(reply).isEqualTo("Try subtracting 5 from both sides.");
		// This SDK version sends the API key as a bearer token.
		assertThat(this.authorization).containsExactly("Bearer sk-ant-api03-test-key");
		assertThat(this.<String>sent(0, "$.model")).isEqualTo("claude-opus-5-5");
		assertThat(this.<Integer>sent(0, "$.max_tokens")).isEqualTo(4000);
		assertThat(this.<Object>sent(0, "$.system").toString()).contains("Be a tutor.");
		assertThat(this.<List<String>>sent(0, "$.messages[*].role")).containsExactly("user", "assistant", "user");
		assertThat(this.<String>sent(0, "$.output_config.effort")).isEqualTo("low");
		assertThat(this.<String>sent(0, "$.tools[0].name")).isEqualTo("compute");
		assertThat(this.<Boolean>sent(0, "$.tools[0].strict")).isTrue();
		assertThat(this.<String>sent(0, "$.tools[0].input_schema.type")).isEqualTo("object");
		assertThat(this.<String>sent(0, "$.tools[0].input_schema.properties.latex.type")).isEqualTo("string");
		assertThat(this.<List<String>>sent(0, "$.tools[0].input_schema.required")).containsExactly("latex");
		assertThat(this.<Boolean>sent(0, "$.tools[0].input_schema.additionalProperties")).isFalse();
		// Sampling parameters and a thinking budget are rejected by current models.
		assertThat(this.requestBodies.get(0)).doesNotContain("temperature").doesNotContain("budget_tokens");
	}

	@Test
	void replyOptsIntoTheRefusalFallbackUnlessSwitchedOff() {
		respond("end_turn", """
				[{"type": "text", "text": "ok"}]""");
		model(true).reply("i", List.of(ChatTurn.user("q")), List.of(), (name, input) -> ToolOutcome.ok(""));
		assertThat(this.<String>sent(0, "$.fallbacks")).isEqualTo("default");
		assertThat(this.betaHeaders.get(0)).contains("server-side-fallback-2026-07-01");

		respond("end_turn", """
				[{"type": "text", "text": "ok"}]""");
		model(false).reply("i", List.of(ChatTurn.user("q")), List.of(), (name, input) -> ToolOutcome.ok(""));
		assertThat(this.requestBodies.get(1)).doesNotContain("fallbacks");
		assertThat(this.betaHeaders.get(1)).doesNotContain("server-side-fallback");
	}

	@Test
	void replyRunsToolCallsAndSendsTheResultsBackWithTheModelsTurn() {
		respond("tool_use", """
				[{"type": "thinking", "thinking": "", "signature": "sig-1"},
				 {"type": "text", "text": "Let me check."},
				 {"type": "tool_use", "id": "toolu_1", "name": "compute", "input": {"latex": "2x+5=15"}},
				 {"type": "tool_use", "id": "toolu_2", "name": "compute", "input": {"latex": "bad+"}}]""");
		respond("end_turn", """
				[{"type": "text", "text": "The engine found x = 5."}]""");
		List<String> calls = new ArrayList<>();

		String reply = model(true).reply("i", List.of(ChatTurn.user("Solve 2x+5=15")), List.of(COMPUTE),
				(name, input) -> {
					calls.add(name + ":" + input.get("latex"));
					return "bad+".equals(input.get("latex")) ? ToolOutcome.failed("INCOMPLETE_INPUT")
							: ToolOutcome.ok("x = 5, verified");
				});

		assertThat(reply).isEqualTo("The engine found x = 5.");
		assertThat(calls).containsExactly("compute:2x+5=15", "compute:bad+");
		assertThat(this.requestBodies).hasSize(2);
		// Second request: original question, the model's whole turn, then both results together.
		assertThat(this.<List<String>>sent(1, "$.messages[*].role")).containsExactly("user", "assistant", "user");
		assertThat(this.<List<String>>sent(1, "$.messages[1].content[*].type")).containsExactly("thinking", "text",
				"tool_use", "tool_use");
		assertThat(this.<String>sent(1, "$.messages[1].content[0].signature")).isEqualTo("sig-1");
		assertThat(this.<List<String>>sent(1, "$.messages[2].content[*].type")).containsExactly("tool_result",
				"tool_result");
		assertThat(this.<String>sent(1, "$.messages[2].content[0].tool_use_id")).isEqualTo("toolu_1");
		assertThat(this.<Object>sent(1, "$.messages[2].content[0].content").toString()).contains("x = 5, verified");
		assertThat(this.<Boolean>sent(1, "$.messages[2].content[0].is_error")).isFalse();
		assertThat(this.<String>sent(1, "$.messages[2].content[1].tool_use_id")).isEqualTo("toolu_2");
		assertThat(this.<Boolean>sent(1, "$.messages[2].content[1].is_error")).isTrue();
	}

	@Test
	void replyReportsAToolThatThrowsToTheModelInsteadOfFailing() {
		respond("tool_use", """
				[{"type": "tool_use", "id": "toolu_1", "name": "compute", "input": {"latex": "x"}}]""");
		respond("end_turn", """
				[{"type": "text", "text": "I could not compute that."}]""");

		String reply = model(true).reply("i", List.of(ChatTurn.user("q")), List.of(COMPUTE), (name, input) -> {
			throw new IllegalStateException("boom");
		});

		assertThat(reply).isEqualTo("I could not compute that.");
		assertThat(this.<Boolean>sent(1, "$.messages[2].content[0].is_error")).isTrue();
		assertThat(this.requestBodies.get(1)).doesNotContain("boom");
	}

	@Test
	void replyStopsAModelThatNeverStopsCallingTools() {
		for (int i = 0; i < 20; i++) {
			respond("tool_use", """
					[{"type": "tool_use", "id": "toolu_%d", "name": "compute", "input": {"latex": "x"}}]""".formatted(i));
		}

		assertThatThrownBy(() -> model(true).reply("i", List.of(ChatTurn.user("q")), List.of(COMPUTE),
				(name, input) -> ToolOutcome.ok("again")))
			.isInstanceOf(AiUnavailableException.class);
		assertThat(this.requestBodies).hasSize(8);
	}

	@Test
	void aRefusalIsReportedAsDeclinedWithoutReadingContent() {
		this.responses.add(new Canned(200, """
				{"id": "msg_test", "type": "message", "role": "assistant", "model": "claude-opus-5-5", "content": [],
				 "stop_reason": "refusal", "stop_sequence": null,
				 "stop_details": {"type": "refusal", "category": null, "explanation": null},
				 "usage": {"input_tokens": 10, "output_tokens": 0}}"""));

		assertThatThrownBy(() -> model(true).reply("i", List.of(ChatTurn.user("q")), List.of(),
				(name, input) -> ToolOutcome.ok("")))
			.isInstanceOf(AiDeclinedException.class);
	}

	@Test
	void aCutOffOrEmptyReplyIsReportedAsUnavailable() {
		respond("max_tokens", """
				[{"type": "text", "text": "The answer is"}]""");
		assertThatThrownBy(() -> model(true).reply("i", List.of(ChatTurn.user("q")), List.of(),
				(name, input) -> ToolOutcome.ok("")))
			.isInstanceOf(AiUnavailableException.class);

		respond("end_turn", "[]");
		assertThatThrownBy(() -> model(true).reply("i", List.of(ChatTurn.user("q")), List.of(),
				(name, input) -> ToolOutcome.ok("")))
			.isInstanceOf(AiUnavailableException.class);
	}

	@Test
	void providerErrorsAreReportedAsUnavailableAndConfigured() {
		for (int status : new int[] { 401, 429, 500, 529 }) {
			this.responses.add(new Canned(status, """
					{"type": "error", "error": {"type": "api_error", "message": "nope"}}"""));
			assertThatThrownBy(() -> model(true).reply("i", List.of(ChatTurn.user("q")), List.of(),
					(name, input) -> ToolOutcome.ok("")))
				.as("HTTP %d", status)
				.isInstanceOfSatisfying(AiUnavailableException.class, (ex) -> assertThat(ex.isConfigured()).isTrue());
		}
	}

	@Test
	void anUnreachableProviderIsReportedAsUnavailable() {
		this.server.stop(0);

		assertThatThrownBy(() -> model(true).reply("i", List.of(ChatTurn.user("q")), List.of(),
				(name, input) -> ToolOutcome.ok("")))
			.isInstanceOf(AiUnavailableException.class);
	}

	@Test
	void generateStructuredSendsASchemaAndParsesTheReplyIntoTheType() {
		respond("end_turn", """
				[{"type": "text", "text": "{\\"topic\\": \\"Linear equations\\", \\"concepts\\": [\\"inverse operations\\"]}"}]""");

		Answer answer = model(true).generateStructured("Explain.", "The solution...", Answer.class);

		assertThat(answer).isEqualTo(new Answer("Linear equations", List.of("inverse operations")));
		assertThat(this.<Object>sent(0, "$.system").toString()).contains("Explain.");
		assertThat(this.<Object>sent(0, "$.messages[0].content").toString()).contains("The solution...");
		assertThat(this.<String>sent(0, "$.output_config.format.type")).isEqualTo("json_schema");
		assertThat(this.<Map<String, Object>>sent(0, "$.output_config.format.schema.properties")).containsKeys("topic",
				"concepts");
		assertThat(this.<String>sent(0, "$.fallbacks")).isEqualTo("default");
	}

	@Test
	void generateStructuredReportsRefusalsAndUnreadableOutput() {
		this.responses.add(new Canned(200, """
				{"id": "msg_test", "type": "message", "role": "assistant", "model": "claude-opus-5-5", "content": [],
				 "stop_reason": "refusal", "stop_sequence": null, "usage": {"input_tokens": 1, "output_tokens": 0}}"""));
		assertThatThrownBy(() -> model(true).generateStructured("i", "x", Answer.class))
			.isInstanceOf(AiDeclinedException.class);

		respond("end_turn", """
				[{"type": "text", "text": "this is not JSON"}]""");
		assertThatThrownBy(() -> model(true).generateStructured("i", "x", Answer.class))
			.isInstanceOf(AiUnavailableException.class);
	}

}
