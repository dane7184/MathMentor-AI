package com.mathmentor.ai.anthropic;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import com.jayway.jsonpath.JsonPath;
import com.mathmentor.ai.AiDeclinedException;
import com.mathmentor.ai.AiUnavailableException;
import com.mathmentor.config.AppProperties;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Runs the real Anthropic SDK against a local HTTP server that plays the Messages API. No
 * request leaves the machine.
 */
class AnthropicVisionModelTest {

	record Reading(boolean containsMath, String latex) {
	}

	private static final byte[] IMAGE = { (byte) 0x89, 'P', 'N', 'G', 1, 2, 3 };

	private HttpServer server;

	private int status = 200;

	private String responseBody;

	private final List<String> requestBodies = new ArrayList<>();

	private final List<String> betaHeaders = new ArrayList<>();

	@BeforeEach
	void startServer() throws IOException {
		this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		this.server.createContext("/v1/messages", (exchange) -> {
			this.requestBodies.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
			this.betaHeaders.add(String.join(",", exchange.getRequestHeaders().getOrDefault("anthropic-beta", List.of())));
			byte[] body = this.responseBody.getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().add("Content-Type", "application/json");
			exchange.sendResponseHeaders(this.status, body.length);
			exchange.getResponseBody().write(body);
			exchange.close();
		});
		this.server.start();
	}

	@AfterEach
	void stopServer() {
		this.server.stop(0);
	}

	private AnthropicVisionModel model(String visionModel) {
		return new AnthropicVisionModel(new AppProperties.Ai(AppProperties.Ai.Provider.ANTHROPIC, "sk-ant-api03-test",
				"claude-opus-5-5", visionModel, "low", 4000, Duration.ofSeconds(10), 0, true,
				"http://127.0.0.1:" + this.server.getAddress().getPort()));
	}

	private void respond(String stopReason, String contentJson) {
		this.responseBody = """
				{"id": "msg_test", "type": "message", "role": "assistant", "model": "claude-opus-5-5",
				 "content": %s, "stop_reason": "%s", "stop_sequence": null,
				 "usage": {"input_tokens": 10, "output_tokens": 5}}""".formatted(contentJson, stopReason);
	}

	private <T> T sent(String path) {
		return JsonPath.read(this.requestBodies.get(0), path);
	}

	@Test
	void sendsTheImageAndASchemaAndParsesTheReply() {
		respond("end_turn", """
				[{"type": "text", "text": "{\\"containsMath\\": true, \\"latex\\": \\"2x+5=15\\"}"}]""");

		Reading reading = model(null).describeImage("Transcribe.", IMAGE, "image/png", Reading.class);

		assertThat(reading).isEqualTo(new Reading(true, "2x+5=15"));
		assertThat(this.<String>sent("$.model")).isEqualTo("claude-opus-5-5");
		assertThat(this.<Object>sent("$.system").toString()).contains("Transcribe.");
		assertThat(this.<List<String>>sent("$.messages[0].content[*].type")).containsExactly("image", "text");
		assertThat(this.<String>sent("$.messages[0].content[0].source.type")).isEqualTo("base64");
		assertThat(this.<String>sent("$.messages[0].content[0].source.media_type")).isEqualTo("image/png");
		assertThat(this.<String>sent("$.messages[0].content[0].source.data"))
			.isEqualTo(Base64.getEncoder().encodeToString(IMAGE));
		assertThat(this.<String>sent("$.output_config.format.type")).isEqualTo("json_schema");
		assertThat(this.<Map<String, Object>>sent("$.output_config.format.schema.properties")).containsKeys("containsMath",
				"latex");
		assertThat(this.<String>sent("$.fallbacks")).isEqualTo("default");
		assertThat(this.betaHeaders.get(0)).contains("server-side-fallback-2026-07-01");
	}

	@Test
	void usesTheVisionModelWhenOneIsConfigured() {
		respond("end_turn", """
				[{"type": "text", "text": "{\\"containsMath\\": false, \\"latex\\": \\"\\"}"}]""");

		Reading reading = model("claude-haiku-5-5").describeImage("i", IMAGE, "image/jpeg", Reading.class);

		assertThat(reading.containsMath()).isFalse();
		assertThat(this.<String>sent("$.model")).isEqualTo("claude-haiku-5-5");
		assertThat(this.<String>sent("$.messages[0].content[0].source.media_type")).isEqualTo("image/jpeg");
	}

	@Test
	void reportsRefusalsUnreadableOutputAndProviderErrors() {
		this.responseBody = """
				{"id": "msg_test", "type": "message", "role": "assistant", "model": "claude-opus-5-5", "content": [],
				 "stop_reason": "refusal", "stop_sequence": null, "usage": {"input_tokens": 1, "output_tokens": 0}}""";
		assertThatThrownBy(() -> model(null).describeImage("i", IMAGE, "image/png", Reading.class))
			.isInstanceOf(AiDeclinedException.class);

		respond("end_turn", """
				[{"type": "text", "text": "I see an equation."}]""");
		assertThatThrownBy(() -> model(null).describeImage("i", IMAGE, "image/png", Reading.class))
			.isInstanceOf(AiUnavailableException.class);

		this.status = 529;
		this.responseBody = """
				{"type": "error", "error": {"type": "overloaded_error", "message": "busy"}}""";
		assertThatThrownBy(() -> model(null).describeImage("i", IMAGE, "image/png", Reading.class))
			.isInstanceOf(AiUnavailableException.class);
	}

}
