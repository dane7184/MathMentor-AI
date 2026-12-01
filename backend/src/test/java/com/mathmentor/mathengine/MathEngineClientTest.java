package com.mathmentor.mathengine;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import com.mathmentor.config.AppProperties;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Checks the wire format against a local HTTP server that plays the engine. */
class MathEngineClientTest {

	private HttpServer server;

	private final AtomicReference<String> requestBody = new AtomicReference<>();

	private final AtomicReference<String> requestPath = new AtomicReference<>();

	private int status = 200;

	private String responseBody = "{}";

	@BeforeEach
	void startServer() throws IOException {
		this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		this.server.createContext("/v1", (exchange) -> {
			this.requestPath.set(exchange.getRequestURI().getPath());
			this.requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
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

	private MathEngineClient client(String baseUrl) {
		return new MathEngineClient(new AppProperties(
				new AppProperties.MathEngine(baseUrl, Duration.ofSeconds(2), Duration.ofSeconds(5)),
				new AppProperties.Cors(List.of("http://localhost:3000")),
				new AppProperties.Security("x".repeat(32), Duration.ofMinutes(15), Duration.ofDays(30)),
				new AppProperties.Ai(AppProperties.Ai.Provider.NONE, null, "claude-opus-5-5", null, "medium", 8000,
						Duration.ofSeconds(30), 0, true, null),
				new AppProperties.Storage(AppProperties.Storage.Type.FILESYSTEM, "build/test-images",
						new AppProperties.Storage.S3(null, null, null, null, null)),
				new AppProperties.RateLimit(false, 20, 20, 60),
				new AppProperties.Mail(null, 587, null, null, true, null, "http://localhost:3000")));
	}

	private MathEngineClient client() {
		return client("http://127.0.0.1:" + this.server.getAddress().getPort());
	}

	@Test
	void sendsTheOperationInTheEnginesSpellingAndReadsTheResult() {
		this.responseBody = """
				{
				  "operation": "solve",
				  "input_latex": "2 x + 5 = 15",
				  "variable": "x",
				  "result_latex": "x = 5",
				  "verified": true,
				  "verification": "Substituted back in.",
				  "steps": [
				    {"description": "Subtract 5.", "expression_latex": "2 x = 10", "verified": true},
				    {"description": "Divide by 2.", "expression_latex": "x = 5", "verified": false}
				  ],
				  "a_field_added_later": 1
				}""";

		MathEngineComputation computation = client().compute(MathOperation.SOLVE, "2x+5=15", null);

		assertThat(this.requestBody.get()).contains("\"operation\":\"solve\"")
			.contains("\"latex\":\"2x+5=15\"")
			.doesNotContain("variable");
		assertThat(computation.inputLatex()).isEqualTo("2 x + 5 = 15");
		assertThat(computation.variable()).isEqualTo("x");
		assertThat(computation.resultLatex()).isEqualTo("x = 5");
		assertThat(computation.verified()).isTrue();
		assertThat(computation.verification()).isEqualTo("Substituted back in.");
		assertThat(computation.steps()).containsExactly(
				new MathEngineComputation.Step("Subtract 5.", "2 x = 10", true),
				new MathEngineComputation.Step("Divide by 2.", "x = 5", false));
	}

	@Test
	void sendsTheVariableWhenOneIsGiven() {
		this.responseBody = """
				{"operation": "solve", "input_latex": "a + b = 3", "variable": "b", "result_latex": "b = 3 - a",
				 "verified": true, "verification": "ok", "steps": []}""";

		client().compute(MathOperation.SOLVE, "a+b=3", "b");

		assertThat(this.requestBody.get()).contains("\"variable\":\"b\"");
	}

	@Test
	void turnsARejectionIntoAnExceptionCarryingTheEnginesCodeAndMessage() {
		this.status = 422;
		this.responseBody = """
				{"error": {"code": "NOT_AN_EQUATION", "message": "There is nothing to solve."}}""";

		assertThatThrownBy(() -> client().compute(MathOperation.SOLVE, "x+1", null))
			.isInstanceOfSatisfying(MathEngineRejectedException.class, (ex) -> {
				assertThat(ex.getCode()).isEqualTo("NOT_AN_EQUATION");
				assertThat(ex.getMessage()).isEqualTo("There is nothing to solve.");
			});
	}

	@Test
	void treatsAValidationErrorFromTheEngineAsARejection() {
		this.status = 422;
		this.responseBody = """
				{"detail": [{"loc": ["body", "latex"], "msg": "String should have at most 20000 characters"}]}""";

		assertThatThrownBy(() -> client().compute(MathOperation.SOLVE, "x", null))
			.isInstanceOfSatisfying(MathEngineRejectedException.class,
					(ex) -> assertThat(ex.getCode()).isEqualTo("CANNOT_COMPUTE"));
	}

	@Test
	void reportsABusyOrFailedEngineAsUnavailable() {
		this.status = 503;
		this.responseBody = """
				{"error": {"code": "ENGINE_BUSY", "message": "The engine is busy."}}""";

		assertThatThrownBy(() -> client().compute(MathOperation.SOLVE, "x=1", null))
			.isInstanceOf(MathEngineUnavailableException.class);
	}

	@Test
	void reportsAnUnreachableEngineAsUnavailable() {
		assertThatThrownBy(() -> client("http://127.0.0.1:1").compute(MathOperation.SOLVE, "x=1", null))
			.isInstanceOf(MathEngineUnavailableException.class);
	}

	@Test
	void reportsAnEmptySuccessBodyAsUnavailable() {
		this.responseBody = "{}";

		assertThatThrownBy(() -> client().compute(MathOperation.SOLVE, "x=1", null))
			.isInstanceOf(MathEngineUnavailableException.class);
	}

	@Test
	void inspectReadsWhatAProblemIsAndWhatCanBeDoneWithIt() {
		this.responseBody = """
				{"input_latex": "2 x + 5 = 15", "kind": "equation", "variables": ["x"], "operations": ["solve"]}""";

		MathEngineInspection inspection = client().inspect("2x+5=15");

		assertThat(this.requestPath.get()).isEqualTo("/v1/inspect");
		assertThat(this.requestBody.get()).isEqualTo("{\"latex\":\"2x+5=15\"}");
		assertThat(inspection)
			.isEqualTo(new MathEngineInspection("2 x + 5 = 15", "equation", List.of("x"), List.of("solve")));
	}

	@Test
	void inspectReportsUnreadableInputAndOutagesLikeCompute() {
		this.status = 422;
		this.responseBody = """
				{"error": {"code": "INCOMPLETE_INPUT", "message": "The problem looks unfinished."}}""";
		assertThatThrownBy(() -> client().inspect("x+")).isInstanceOfSatisfying(MathEngineRejectedException.class,
				(ex) -> assertThat(ex.getCode()).isEqualTo("INCOMPLETE_INPUT"));

		this.status = 503;
		assertThatThrownBy(() -> client().inspect("x")).isInstanceOf(MathEngineUnavailableException.class);

		this.status = 200;
		this.responseBody = "{}";
		assertThatThrownBy(() -> client().inspect("x")).isInstanceOf(MathEngineUnavailableException.class);
	}

	@Test
	void generatesPracticeChecksAnAnswerAndPlots() {
		this.responseBody = """
				{"topic": "linear_equations", "difficulty": "easy", "questions": [
				  {"question_latex": "2 x + 5 = 15", "operation": "solve", "variable": "x",
				   "instruction": "Solve for x.", "answer_latex": "x = 5"}]}""";
		MathEnginePractice practice = client().generatePractice("linear_equations", "easy", 1);
		assertThat(this.requestPath.get()).isEqualTo("/v1/practice/generate");
		assertThat(this.requestBody.get()).contains("\"topic\":\"linear_equations\"").contains("\"count\":1");
		assertThat(practice.questions()).containsExactly(
				new MathEnginePractice.Question("2 x + 5 = 15", "solve", "x", "Solve for x.", "x = 5"));

		this.responseBody = """
				{"correct": false, "expected_latex": "x = 5"}""";
		MathEngineAnswerCheck check = client().checkAnswer(MathOperation.SOLVE, "2 x + 5 = 15", "4", "x");
		assertThat(this.requestPath.get()).isEqualTo("/v1/practice/check");
		assertThat(this.requestBody.get()).contains("\"operation\":\"solve\"")
			.contains("\"question_latex\":\"2 x + 5 = 15\"")
			.contains("\"answer_latex\":\"4\"");
		assertThat(check).isEqualTo(new MathEngineAnswerCheck(false, "x = 5"));

		this.responseBody = """
				{"input_latex": "\\frac{1}{x}", "variable": "x", "points": [[-1.0, -1.0], [0.0, null], [1.0, 1.0]]}""";
		MathEnginePlot plot = client().plot("\frac{1}{x}", -1, 1, 3);
		assertThat(this.requestPath.get()).isEqualTo("/v1/plot");
		assertThat(this.requestBody.get()).contains("\"x_min\":-1.0").contains("\"x_max\":1.0").contains("\"points\":3");
		assertThat(plot.points()).hasSize(3);
		assertThat(plot.points().get(1).get(1)).isNull();
		assertThat(plot.points().get(2)).containsExactly(1.0, 1.0);
	}

	@Test
	void emptyPracticeCheckAndPlotResponsesAreReportedAsUnavailable() {
		this.responseBody = "{}";

		assertThatThrownBy(() -> client().generatePractice("linear_equations", "easy", 1))
			.isInstanceOf(MathEngineUnavailableException.class);
		assertThatThrownBy(() -> client().checkAnswer(MathOperation.SOLVE, "x=1", "1", "x"))
			.isInstanceOf(MathEngineUnavailableException.class);
		assertThatThrownBy(() -> client().plot("x", 0, 1, 2)).isInstanceOf(MathEngineUnavailableException.class);
	}

}
