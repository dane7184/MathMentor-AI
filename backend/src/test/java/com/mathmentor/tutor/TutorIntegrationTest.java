package com.mathmentor.tutor;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
import com.mathmentor.ai.AiDeclinedException;
import com.mathmentor.ai.AiUnavailableException;
import com.mathmentor.ai.ChatTurn;
import com.mathmentor.ai.ModelTool;
import com.mathmentor.ai.ToolExecutor;
import com.mathmentor.ai.ToolExecutor.ToolOutcome;
import com.mathmentor.ai.TutorModel;
import com.mathmentor.mathengine.MathEngineClient;
import com.mathmentor.mathengine.MathEngineComputation;
import com.mathmentor.mathengine.MathOperation;
import com.mathmentor.support.ApiIntegrationTest;
import com.mathmentor.support.ApiTestClient.Session;
import com.mathmentor.tutor.SolutionExplanation.StepExplanation;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The tutor's API with the language model and the math engine replaced by mocks. What is
 * checked here is what the application does around the model: what it tells the model,
 * what it stores, and that the model cannot alter the engine's mathematics.
 */
class TutorIntegrationTest extends ApiIntegrationTest {

	private static final MathEngineComputation LINEAR = new MathEngineComputation("solve", "2 x + 5 = 15", "x", "x = 5",
			true, "The solution satisfies the original equation when substituted back in.",
			List.of(new MathEngineComputation.Step("Subtract 5 from both sides.", "2 x = 10", true),
					new MathEngineComputation.Step("Divide both sides by 2.", "x = 5", true)));

	@MockitoBean
	TutorModel tutorModel;

	@MockitoBean
	MathEngineClient mathEngine;

	@Autowired
	JdbcTemplate jdbcTemplate;

	// ------------------------------------------------------------- helpers

	private String createProblem(Session session, String latex) throws Exception {
		String body = this.api
			.perform(post("/api/v1/problems").contentType(MediaType.APPLICATION_JSON).content("""
					{"inputLatex": "%s"}""".formatted(latex)), session)
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return JsonPath.read(body, "$.data.id");
	}

	/** A problem with one engine solution; returns {problemId, solutionId}. */
	private String[] solvedProblem(Session session) throws Exception {
		String problemId = createProblem(session, "2x+5=15");
		given(this.mathEngine.compute(MathOperation.SOLVE, "2x+5=15", null)).willReturn(LINEAR);
		String body = this.api
			.perform(post("/api/v1/problems/" + problemId + "/solutions").contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"operation": "SOLVE"}"""), session)
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return new String[] { problemId, JsonPath.read(body, "$.data.id") };
	}

	private ResultActions explain(Session session, String problemId, String solutionId) throws Exception {
		return this.api.perform(post("/api/v1/problems/" + problemId + "/solutions/" + solutionId + "/explanation"),
				session);
	}

	private String createSession(Session session, String json) throws Exception {
		String body = this.api
			.perform(post("/api/v1/tutor/sessions").contentType(MediaType.APPLICATION_JSON).content(json), session)
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return JsonPath.read(body, "$.data.id");
	}

	private ResultActions send(Session session, String sessionId, String content) throws Exception {
		return this.api.perform(post("/api/v1/tutor/sessions/" + sessionId + "/messages")
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"content": "%s"}""".formatted(content)), session);
	}

	private void tutorReplies(String reply) {
		given(this.tutorModel.reply(anyString(), anyList(), anyList(), any())).willReturn(reply);
	}

	private void modelExplains(SolutionExplanation explanation) {
		given(this.tutorModel.generateStructured(anyString(), anyString(), eq(SolutionExplanation.class)))
			.willReturn(explanation);
	}

	private int storedMessages(String sessionId) {
		return this.jdbcTemplate.queryForObject("SELECT count(*) FROM chat_messages WHERE session_id = ?::uuid",
				Integer.class, sessionId);
	}

	private void fillSession(String sessionId, int messages) {
		this.jdbcTemplate.update(
				"INSERT INTO chat_messages (session_id, position, role, content) "
						+ "SELECT ?::uuid, n, CASE WHEN n % 2 = 1 THEN 'USER' ELSE 'ASSISTANT' END, 'message ' || n "
						+ "FROM generate_series(1, ?) AS n",
				sessionId, messages);
	}

	// ------------------------------------------------------------- explanations

	@Test
	void explainStoresTheModelsWordsOnTheEnginesSteps() throws Exception {
		Session session = this.api.newUser();
		String[] ids = solvedProblem(session);
		modelExplains(new SolutionExplanation("  Linear equations ",
				List.of("inverse operations", " balancing an equation ", "inverse operations", " "),
				List.of(new StepExplanation(1, " Subtracting 5 undoes the + 5. "),
						new StepExplanation(2, "Dividing by 2 undoes the multiplication."))));

		explain(session, ids[0], ids[1]).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.steps[0].explanation").value("Subtracting 5 undoes the + 5."))
			.andExpect(jsonPath("$.data.steps[1].explanation").value("Dividing by 2 undoes the multiplication."))
			.andExpect(jsonPath("$.data.concepts.length()").value(2))
			.andExpect(jsonPath("$.data.concepts[0]").value("inverse operations"))
			.andExpect(jsonPath("$.data.concepts[1]").value("balancing an equation"))
			// The mathematics is untouched.
			.andExpect(jsonPath("$.data.steps[0].expressionLatex").value("2 x = 10"))
			.andExpect(jsonPath("$.data.steps[0].description").value("Subtract 5 from both sides."))
			.andExpect(jsonPath("$.data.resultLatex").value("x = 5"))
			.andExpect(jsonPath("$.data.verified").value(true));

		// Persisted, and the topic is recorded on the problem.
		this.api.perform(get("/api/v1/problems/" + ids[0] + "/solutions/" + ids[1]), session)
			.andExpect(jsonPath("$.data.steps[1].explanation").value("Dividing by 2 undoes the multiplication."))
			.andExpect(jsonPath("$.data.concepts[0]").value("inverse operations"));
		this.api.perform(get("/api/v1/problems/" + ids[0]), session)
			.andExpect(jsonPath("$.data.topic").value("Linear equations"));
	}

	@Test
	void explainGivesTheModelTheEnginesSolutionIncludingWhatIsNotVerified() throws Exception {
		Session session = this.api.newUser();
		String problemId = createProblem(session, "x");
		given(this.mathEngine.compute(any(), any(), any())).willReturn(new MathEngineComputation("evaluate", "x", null,
				"x", false, "No independent check applies.",
				List.of(new MathEngineComputation.Step("Simplify the expression.", "x", false))));
		String body = this.api
			.perform(post("/api/v1/problems/" + problemId + "/solutions").contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"operation": "EVALUATE"}"""), session)
			.andReturn()
			.getResponse()
			.getContentAsString();
		modelExplains(new SolutionExplanation("Algebra", List.of(), List.of(new StepExplanation(1, "Nothing to do."))));

		explain(session, problemId, JsonPath.read(body, "$.data.id")).andExpect(status().isOk());

		ArgumentCaptor<String> instructions = ArgumentCaptor.forClass(String.class);
		ArgumentCaptor<String> input = ArgumentCaptor.forClass(String.class);
		verify(this.tutorModel).generateStructured(instructions.capture(), input.capture(),
				eq(SolutionExplanation.class));
		assertThat(instructions.getValue()).contains("computed and checked by a symbolic math engine")
			.contains("Do not change, correct, or add to the mathematics");
		assertThat(input.getValue()).contains("Operation: EVALUATE")
			.contains("Step 1 (NOT verified): Simplify the expression.")
			.contains("Final answer (LaTeX): x")
			.contains("Answer verified by the engine: NO")
			.contains("How it was checked: No independent check applies.");
	}

	@Test
	void explainRejectsAnAnswerThatSkipsAStepAndStoresNothing() throws Exception {
		Session session = this.api.newUser();
		String[] ids = solvedProblem(session);
		modelExplains(new SolutionExplanation("Linear equations", List.of("x"),
				List.of(new StepExplanation(1, "Only the first step."), new StepExplanation(7, "No such step."),
						new StepExplanation(2, "  "))));

		explain(session, ids[0], ids[1]).andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.error.code").value("AI_UNAVAILABLE"));

		this.api.perform(get("/api/v1/problems/" + ids[0] + "/solutions/" + ids[1]), session)
			.andExpect(jsonPath("$.data.steps[0].explanation").doesNotExist())
			.andExpect(jsonPath("$.data.concepts.length()").value(0));
		this.api.perform(get("/api/v1/problems/" + ids[0]), session).andExpect(jsonPath("$.data.topic").doesNotExist());
	}

	@Test
	void explainTruncatesOverlongTextAndIgnoresExtraSteps() throws Exception {
		Session session = this.api.newUser();
		String[] ids = solvedProblem(session);
		modelExplains(new SolutionExplanation("T".repeat(500), List.of("c".repeat(500)),
				List.of(new StepExplanation(1, "e".repeat(5000)), new StepExplanation(2, "Fine."),
						new StepExplanation(3, "Extra."), new StepExplanation(1, "A second answer for step 1."))));

		String body = explain(session, ids[0], ids[1]).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.steps.length()").value(2))
			.andReturn()
			.getResponse()
			.getContentAsString();

		assertThat(JsonPath.<String>read(body, "$.data.steps[0].explanation")).hasSize(2000).startsWith("eee");
		assertThat(JsonPath.<String>read(body, "$.data.concepts[0]")).hasSize(80);
	}

	@Test
	void explainReportsModelFailuresAndRefusals() throws Exception {
		Session session = this.api.newUser();
		String[] ids = solvedProblem(session);

		given(this.tutorModel.generateStructured(anyString(), anyString(), eq(SolutionExplanation.class)))
			.willThrow(new AiUnavailableException("HTTP 529", null));
		explain(session, ids[0], ids[1]).andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.error.code").value("AI_UNAVAILABLE"))
			.andExpect(
					jsonPath("$.error.message").value("The tutor is not available right now. Try again in a moment."));

		willThrow(new AiDeclinedException("refusal")).given(this.tutorModel)
			.generateStructured(anyString(), anyString(), eq(SolutionExplanation.class));
		explain(session, ids[0], ids[1]).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.error.code").value("AI_DECLINED"));
	}

	@Test
	void explainIsLimitedToTheOwnersSolutions() throws Exception {
		Session owner = this.api.newUser();
		Session other = this.api.newUser();
		String[] ids = solvedProblem(owner);

		explain(other, ids[0], ids[1]).andExpect(status().isNotFound());
		explain(owner, ids[0], UUID.randomUUID().toString()).andExpect(status().isNotFound());
		this.mockMvc.perform(post("/api/v1/problems/" + ids[0] + "/solutions/" + ids[1] + "/explanation"))
			.andExpect(status().isUnauthorized());

		verify(this.tutorModel, never()).generateStructured(any(), any(), any());
	}

	// ------------------------------------------------------------- chat

	@Test
	void sendStoresTheQuestionAndTheTutorsReplyInOrder() throws Exception {
		Session session = this.api.newUser();
		String sessionId = createSession(session, "{}");
		tutorReplies("What happens if you subtract 5 from both sides?");

		send(session, sessionId, "  How do I solve 2x+5=15?  ").andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.userMessage.role").value("USER"))
			.andExpect(jsonPath("$.data.userMessage.content").value("How do I solve 2x+5=15?"))
			.andExpect(jsonPath("$.data.tutorMessage.role").value("ASSISTANT"))
			.andExpect(
					jsonPath("$.data.tutorMessage.content").value("What happens if you subtract 5 from both sides?"));
		tutorReplies("Exactly. Now divide by 2.");
		send(session, sessionId, "I get 2x=10").andExpect(status().isCreated());

		this.api.perform(get("/api/v1/tutor/sessions/" + sessionId), session)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.title").value("How do I solve 2x+5=15?"))
			.andExpect(jsonPath("$.data.messages.length()").value(4))
			.andExpect(jsonPath("$.data.messages[0].content").value("How do I solve 2x+5=15?"))
			.andExpect(jsonPath("$.data.messages[1].role").value("ASSISTANT"))
			.andExpect(jsonPath("$.data.messages[2].content").value("I get 2x=10"))
			.andExpect(jsonPath("$.data.messages[3].content").value("Exactly. Now divide by 2."));
	}

	@Test
	void sendShowsTheModelTheWholeConversationAndTheComputeTool() throws Exception {
		Session session = this.api.newUser();
		String sessionId = createSession(session, "{}");
		tutorReplies("First reply.");
		send(session, sessionId, "First question").andExpect(status().isCreated());
		tutorReplies("Second reply.");
		send(session, sessionId, "Second question").andExpect(status().isCreated());

		@SuppressWarnings("unchecked")
		ArgumentCaptor<List<ChatTurn>> history = ArgumentCaptor.forClass(List.class);
		@SuppressWarnings("unchecked")
		ArgumentCaptor<List<ModelTool>> tools = ArgumentCaptor.forClass(List.class);
		ArgumentCaptor<String> instructions = ArgumentCaptor.forClass(String.class);
		verify(this.tutorModel, times(2)).reply(instructions.capture(), history.capture(), tools.capture(), any());

		assertThat(history.getValue()).containsExactly(ChatTurn.user("First question"), ChatTurn.tutor("First reply."),
				ChatTurn.user("Second question"));
		assertThat(tools.getValue()).extracting(ModelTool::name).containsExactly("compute");
		assertThat(instructions.getValue()).contains("Never calculate results yourself")
			.doesNotContain("The student is working on this problem");
	}

	@Test
	void theModelsToolCallsAreAnsweredByTheMathEngine() throws Exception {
		Session session = this.api.newUser();
		String sessionId = createSession(session, "{}");
		given(this.mathEngine.compute(MathOperation.SOLVE, "2x+5=15", null)).willReturn(LINEAR);
		// A model that, like the real one, asks the tool before answering.
		given(this.tutorModel.reply(anyString(), anyList(), anyList(), any())).willAnswer((invocation) -> {
			ToolExecutor executor = invocation.getArgument(3);
			ToolOutcome outcome = executor.execute("compute",
					Map.of("operation", "solve", "latex", "2x+5=15", "variable", ""));
			String result = outcome.content().lines().filter((line) -> line.startsWith("Result")).findFirst().orElseThrow();
			return "The engine says: " + result;
		});

		send(session, sessionId, "What is the answer to 2x+5=15?").andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.tutorMessage.content").value("The engine says: Result (LaTeX): x = 5"));

		verify(this.mathEngine).compute(MathOperation.SOLVE, "2x+5=15", null);
	}

	@Test
	void aSessionAboutAProblemTellsTheModelTheProblemAndTheEnginesResults() throws Exception {
		Session session = this.api.newUser();
		String[] ids = solvedProblem(session);
		String sessionId = createSession(session, """
				{"problemId": "%s", "title": "  Homework 3  "}""".formatted(ids[0]));
		tutorReplies("Start by isolating the term with x.");

		send(session, sessionId, "I am stuck").andExpect(status().isCreated());

		ArgumentCaptor<String> instructions = ArgumentCaptor.forClass(String.class);
		verify(this.tutorModel).reply(instructions.capture(), anyList(), anyList(), any());
		assertThat(instructions.getValue()).contains("The student is working on this problem (LaTeX): 2x+5=15")
			.contains("Step 1 (verified): Subtract 5 from both sides.")
			.contains("Final answer (LaTeX): x = 5")
			.contains("Answer verified by the engine: yes");
		this.api.perform(get("/api/v1/tutor/sessions/" + sessionId), session)
			.andExpect(jsonPath("$.data.problemId").value(ids[0]))
			.andExpect(jsonPath("$.data.title").value("Homework 3"));
	}

	@Test
	void aSessionCannotBeAttachedToAnotherUsersProblem() throws Exception {
		Session owner = this.api.newUser();
		Session other = this.api.newUser();
		String problemId = createProblem(owner, "x=1");

		this.api
			.perform(post("/api/v1/tutor/sessions").contentType(MediaType.APPLICATION_JSON).content("""
					{"problemId": "%s"}""".formatted(problemId)), other)
			.andExpect(status().isNotFound());
	}

	@Test
	void nothingIsStoredWhenTheTutorCannotAnswer() throws Exception {
		Session session = this.api.newUser();
		String sessionId = createSession(session, "{}");

		given(this.tutorModel.reply(anyString(), anyList(), anyList(), any()))
			.willThrow(new AiUnavailableException("timeout", null));
		send(session, sessionId, "Hello").andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.error.code").value("AI_UNAVAILABLE"));

		// willThrow(..).given(..) re-stubs without invoking the stub that already throws.
		willThrow(new AiDeclinedException("refusal")).given(this.tutorModel)
			.reply(anyString(), anyList(), anyList(), any());
		send(session, sessionId, "Hello").andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.error.code").value("AI_DECLINED"));

		assertThat(storedMessages(sessionId)).isZero();
		this.api.perform(get("/api/v1/tutor/sessions/" + sessionId), session)
			.andExpect(jsonPath("$.data.title").doesNotExist());
	}

	@Test
	void sendValidatesTheMessageBeforeCallingTheModel() throws Exception {
		Session session = this.api.newUser();
		String sessionId = createSession(session, "{}");

		send(session, sessionId, "   ").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.fields.content").value("Message is required."));
		send(session, sessionId, "x".repeat(4001)).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.fields.content").exists());

		verify(this.tutorModel, never()).reply(any(), any(), any(), any());
	}

	@Test
	void aFullSessionRefusesMoreMessagesWithoutCallingTheModel() throws Exception {
		Session session = this.api.newUser();
		String sessionId = createSession(session, "{}");
		fillSession(sessionId, TutorChatService.MAX_MESSAGES_PER_SESSION);

		send(session, sessionId, "One more").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("CHAT_SESSION_FULL"));

		verify(this.tutorModel, never()).reply(any(), any(), any(), any());
	}

	@Test
	void onlyTheMostRecentMessagesAreShownToTheModel() throws Exception {
		Session session = this.api.newUser();
		String sessionId = createSession(session, "{}");
		fillSession(sessionId, 100);
		tutorReplies("Reply.");

		send(session, sessionId, "Latest question").andExpect(status().isCreated());

		@SuppressWarnings("unchecked")
		ArgumentCaptor<List<ChatTurn>> history = ArgumentCaptor.forClass(List.class);
		verify(this.tutorModel).reply(anyString(), history.capture(), anyList(), any());
		assertThat(history.getValue()).hasSize(TutorChatService.HISTORY_WINDOW + 1);
		assertThat(history.getValue().get(0)).isEqualTo(ChatTurn.user("message 61"));
		assertThat(history.getValue()).last().isEqualTo(ChatTurn.user("Latest question"));
		// The new messages continue the numbering.
		assertThat(this.jdbcTemplate.queryForObject(
				"SELECT max(position) FROM chat_messages WHERE session_id = ?::uuid", Integer.class, sessionId))
			.isEqualTo(102);
	}

	@Test
	void sessionsAreListedNewestFirstAndBelongToTheirOwner() throws Exception {
		Session owner = this.api.newUser();
		Session other = this.api.newUser();
		createSession(owner, """
				{"title": "First"}""");
		String second = createSession(owner, """
				{"title": "Second"}""");
		createSession(other, "{}");

		this.api.perform(get("/api/v1/tutor/sessions"), owner)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalItems").value(2))
			.andExpect(jsonPath("$.data.items[0].id").value(second))
			.andExpect(jsonPath("$.data.items[0].title").value("Second"))
			.andExpect(jsonPath("$.data.items[0].messages").doesNotExist())
			.andExpect(jsonPath("$.data.items[1].title").value("First"));

		this.api.perform(get("/api/v1/tutor/sessions/" + second), other).andExpect(status().isNotFound());
		send(other, second, "Hello").andExpect(status().isNotFound());
		this.api.perform(delete("/api/v1/tutor/sessions/" + second), other).andExpect(status().isNotFound());
		this.mockMvc.perform(get("/api/v1/tutor/sessions")).andExpect(status().isUnauthorized());
		verify(this.tutorModel, never()).reply(any(), any(), any(), any());
	}

	@Test
	void deletingASessionDeletesItsMessages() throws Exception {
		Session session = this.api.newUser();
		String sessionId = createSession(session, "{}");
		tutorReplies("Hi.");
		send(session, sessionId, "Hello").andExpect(status().isCreated());

		this.api.perform(delete("/api/v1/tutor/sessions/" + sessionId), session).andExpect(status().isNoContent());

		this.api.perform(get("/api/v1/tutor/sessions/" + sessionId), session).andExpect(status().isNotFound());
		assertThat(storedMessages(sessionId)).isZero();
	}

}
