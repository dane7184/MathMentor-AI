package com.mathmentor.practice;

import java.util.List;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
import com.mathmentor.mathengine.MathEngineAnswerCheck;
import com.mathmentor.mathengine.MathEngineClient;
import com.mathmentor.mathengine.MathEnginePractice;
import com.mathmentor.mathengine.MathEngineRejectedException;
import com.mathmentor.mathengine.MathEngineUnavailableException;
import com.mathmentor.mathengine.MathOperation;
import com.mathmentor.support.ApiIntegrationTest;
import com.mathmentor.support.ApiTestClient.Session;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The practice API with the math engine replaced by a mock. Question generation and
 * marking are the engine's and are tested there; this checks what the application stores
 * and what it lets the student see.
 */
class PracticeIntegrationTest extends ApiIntegrationTest {

	private static final MathEnginePractice LINEAR = new MathEnginePractice("linear_equations", "easy",
			List.of(new MathEnginePractice.Question("2 x + 5 = 15", "solve", "x", "Solve for x.", "x = 5"),
					new MathEnginePractice.Question("3 x - 1 = 8", "solve", "x", "Solve for x.", "x = 3")));

	@MockitoBean
	MathEngineClient mathEngine;

	@Autowired
	JdbcTemplate jdbcTemplate;

	// ------------------------------------------------------------- helpers

	private ResultActions createSet(Session session, String json) throws Exception {
		return this.api.perform(post("/api/v1/practice/sets").contentType(MediaType.APPLICATION_JSON).content(json),
				session);
	}

	/** Creates the two-question linear set and returns {setId, firstQuestionId, secondQuestionId}. */
	private String[] linearSet(Session session) throws Exception {
		given(this.mathEngine.generatePractice("linear_equations", "easy", 2)).willReturn(LINEAR);
		String body = createSet(session, """
				{"topic": "LINEAR_EQUATIONS", "difficulty": "EASY", "count": 2}""").andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return new String[] { JsonPath.read(body, "$.data.id"), JsonPath.read(body, "$.data.questions[0].id"),
				JsonPath.read(body, "$.data.questions[1].id") };
	}

	private ResultActions answer(Session session, String setId, String questionId, String latex) throws Exception {
		return this.api.perform(post("/api/v1/practice/sets/" + setId + "/questions/" + questionId + "/attempts")
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"answerLatex": "%s"}""".formatted(latex)), session);
	}

	private void engineMarks(String questionLatex, String answer, boolean correct, String expected) {
		given(this.mathEngine.checkAnswer(MathOperation.SOLVE, questionLatex, answer, "x"))
			.willReturn(new MathEngineAnswerCheck(correct, expected));
	}

	private int storedAttempts(String questionId) {
		return this.jdbcTemplate.queryForObject("SELECT count(*) FROM practice_attempts WHERE question_id = ?::uuid",
				Integer.class, questionId);
	}

	// ------------------------------------------------------------- sets

	@Test
	void optionsListTheTopicsAndDifficulties() throws Exception {
		this.api.perform(get("/api/v1/practice/options"), this.api.newUser())
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.topics.length()").value(6))
			.andExpect(jsonPath("$.data.topics[0].topic").value("LINEAR_EQUATIONS"))
			.andExpect(jsonPath("$.data.topics[0].label").value("Linear equations"))
			.andExpect(jsonPath("$.data.difficulties[0]").value("EASY"))
			.andExpect(jsonPath("$.data.maxQuestions").value(10));
	}

	@Test
	void createStoresTheEnginesQuestionsAndKeepsTheAnswersHidden() throws Exception {
		Session session = this.api.newUser();
		given(this.mathEngine.generatePractice("linear_equations", "easy", 2)).willReturn(LINEAR);

		String body = createSet(session, """
				{"topic": "LINEAR_EQUATIONS", "difficulty": "EASY", "count": 2}""").andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.topic").value("LINEAR_EQUATIONS"))
			.andExpect(jsonPath("$.data.topicLabel").value("Linear equations"))
			.andExpect(jsonPath("$.data.difficulty").value("EASY"))
			.andExpect(jsonPath("$.data.questionCount").value(2))
			.andExpect(jsonPath("$.data.solvedCount").value(0))
			.andExpect(jsonPath("$.data.questions[0].position").value(1))
			.andExpect(jsonPath("$.data.questions[0].instruction").value("Solve for x."))
			.andExpect(jsonPath("$.data.questions[0].questionLatex").value("2 x + 5 = 15"))
			.andExpect(jsonPath("$.data.questions[0].attempts").value(0))
			.andExpect(jsonPath("$.data.questions[0].solved").value(false))
			.andExpect(jsonPath("$.data.questions[0].answerLatex").doesNotExist())
			.andExpect(jsonPath("$.data.questions[1].questionLatex").value("3 x - 1 = 8"))
			.andReturn()
			.getResponse()
			.getContentAsString();

		assertThat(body).doesNotContain("x = 5").doesNotContain("x = 3");
		// Read back from the database: still no answers.
		String setId = JsonPath.read(body, "$.data.id");
		String reread = this.api.perform(get("/api/v1/practice/sets/" + setId), session)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.questions.length()").value(2))
			.andReturn()
			.getResponse()
			.getContentAsString();
		assertThat(reread).doesNotContain("x = 5").doesNotContain("x = 3");
	}

	@Test
	void createUsesFiveQuestionsByDefaultAndValidatesTheRequest() throws Exception {
		Session session = this.api.newUser();
		given(this.mathEngine.generatePractice("derivatives", "hard", 5)).willReturn(new MathEnginePractice(
				"derivatives", "hard", List.of(new MathEnginePractice.Question("\\sin{\\left(x \\right)}",
						"differentiate", "x", "Differentiate with respect to x.", "\\cos{\\left(x \\right)}"))));

		createSet(session, """
				{"topic": "DERIVATIVES", "difficulty": "HARD"}""").andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.questions[0].questionLatex").value("\\sin{\\left(x \\right)}"));

		createSet(session, "{}").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.fields.topic").value("Topic is required."))
			.andExpect(jsonPath("$.error.fields.difficulty").value("Difficulty is required."));
		createSet(session, """
				{"topic": "DERIVATIVES", "difficulty": "HARD", "count": 11}""").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.fields.count").value("Ask for at most 10 questions."));
		createSet(session, """
				{"topic": "GEOMETRY", "difficulty": "HARD"}""").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("MALFORMED_REQUEST"));
	}

	@Test
	void nothingIsStoredWhenTheEngineCannotGenerate() throws Exception {
		Session session = this.api.newUser();
		given(this.mathEngine.generatePractice(anyString(), anyString(), anyInt()))
			.willThrow(new MathEngineUnavailableException("down", null));

		createSet(session, """
				{"topic": "INTEGRALS", "difficulty": "EASY"}""").andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.error.code").value("MATH_ENGINE_UNAVAILABLE"));

		this.api.perform(get("/api/v1/practice/sets"), session).andExpect(jsonPath("$.data.totalItems").value(0));
	}

	// ------------------------------------------------------------- attempts

	@Test
	void aRightAnswerSolvesTheQuestionAndRevealsTheEnginesAnswer() throws Exception {
		Session session = this.api.newUser();
		String[] ids = linearSet(session);
		engineMarks("2 x + 5 = 15", "\\frac{10}{2}", true, "x = 5");

		answer(session, ids[0], ids[1], "  \\\\frac{10}{2} ").andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.correct").value(true))
			.andExpect(jsonPath("$.data.attemptNumber").value(1))
			.andExpect(jsonPath("$.data.attemptsLeft").value(0))
			.andExpect(jsonPath("$.data.answerLatex").value("x = 5"));

		this.api.perform(get("/api/v1/practice/sets/" + ids[0]), session)
			.andExpect(jsonPath("$.data.solvedCount").value(1))
			.andExpect(jsonPath("$.data.questions[0].solved").value(true))
			.andExpect(jsonPath("$.data.questions[0].attempts").value(1))
			.andExpect(jsonPath("$.data.questions[0].answerLatex").value("x = 5"))
			// The other question's answer is still hidden.
			.andExpect(jsonPath("$.data.questions[1].solved").value(false))
			.andExpect(jsonPath("$.data.questions[1].answerLatex").doesNotExist());

		// A solved question takes no more answers.
		answer(session, ids[0], ids[1], "5").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("ALREADY_SOLVED"));
		assertThat(storedAttempts(ids[1])).isEqualTo(1);
	}

	@Test
	void theAnswerIsRevealedOnlyAfterThreeWrongAttempts() throws Exception {
		Session session = this.api.newUser();
		String[] ids = linearSet(session);
		given(this.mathEngine.checkAnswer(eq(MathOperation.SOLVE), eq("2 x + 5 = 15"), anyString(), eq("x")))
			.willReturn(new MathEngineAnswerCheck(false, "x = 5"));

		answer(session, ids[0], ids[1], "1").andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.correct").value(false))
			.andExpect(jsonPath("$.data.attemptNumber").value(1))
			.andExpect(jsonPath("$.data.attemptsLeft").value(9))
			.andExpect(jsonPath("$.data.answerLatex").doesNotExist());
		answer(session, ids[0], ids[1], "2").andExpect(jsonPath("$.data.answerLatex").doesNotExist());
		this.api.perform(get("/api/v1/practice/sets/" + ids[0]), session)
			.andExpect(jsonPath("$.data.questions[0].attempts").value(2))
			.andExpect(jsonPath("$.data.questions[0].answerLatex").doesNotExist());

		answer(session, ids[0], ids[1], "3").andExpect(jsonPath("$.data.attemptNumber").value(3))
			.andExpect(jsonPath("$.data.correct").value(false))
			.andExpect(jsonPath("$.data.answerLatex").value("x = 5"));
		this.api.perform(get("/api/v1/practice/sets/" + ids[0]), session)
			.andExpect(jsonPath("$.data.questions[0].solved").value(false))
			.andExpect(jsonPath("$.data.questions[0].answerLatex").value("x = 5"))
			.andExpect(jsonPath("$.data.solvedCount").value(0));
	}

	@Test
	void aQuestionStopsTakingAnswersAfterTheLimit() throws Exception {
		Session session = this.api.newUser();
		String[] ids = linearSet(session);
		given(this.mathEngine.checkAnswer(any(), anyString(), anyString(), anyString()))
			.willReturn(new MathEngineAnswerCheck(false, "x = 5"));
		for (int attempt = 1; attempt <= PracticeService.MAX_ATTEMPTS; attempt++) {
			answer(session, ids[0], ids[1], String.valueOf(attempt)).andExpect(status().isCreated())
				.andExpect(jsonPath("$.data.attemptsLeft").value(PracticeService.MAX_ATTEMPTS - attempt));
		}

		answer(session, ids[0], ids[1], "99").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("NO_ATTEMPTS_LEFT"));

		assertThat(storedAttempts(ids[1])).isEqualTo(PracticeService.MAX_ATTEMPTS);
	}

	@Test
	void anAnswerTheEngineCannotReadIsAnErrorAndNotAnAttempt() throws Exception {
		Session session = this.api.newUser();
		String[] ids = linearSet(session);
		given(this.mathEngine.checkAnswer(any(), anyString(), eq("x+"), anyString()))
			.willThrow(new MathEngineRejectedException("INCOMPLETE_INPUT", "The problem looks unfinished."));

		answer(session, ids[0], ids[1], "x+").andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.error.code").value("INCOMPLETE_INPUT"));
		answer(session, ids[0], ids[1], " ").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.fields.answerLatex").value("Answer is required."));

		assertThat(storedAttempts(ids[1])).isZero();
		this.api.perform(get("/api/v1/practice/sets/" + ids[0]), session)
			.andExpect(jsonPath("$.data.questions[0].attempts").value(0));
	}

	@Test
	void practiceIsPrivateToItsOwner() throws Exception {
		Session owner = this.api.newUser();
		Session other = this.api.newUser();
		String[] ids = linearSet(owner);
		String[] othersIds = linearSet(other);

		this.api.perform(get("/api/v1/practice/sets/" + ids[0]), other).andExpect(status().isNotFound());
		answer(other, ids[0], ids[1], "5").andExpect(status().isNotFound());
		this.api.perform(delete("/api/v1/practice/sets/" + ids[0]), other).andExpect(status().isNotFound());
		// A real question id cannot be reached through a set it does not belong to.
		answer(other, othersIds[0], ids[1], "5").andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.message").value("Question was not found."));
		answer(owner, ids[0], UUID.randomUUID().toString(), "5").andExpect(status().isNotFound());
		this.mockMvc.perform(get("/api/v1/practice/sets")).andExpect(status().isUnauthorized());

		verify(this.mathEngine, never()).checkAnswer(any(), any(), any(), any());
	}

	// ------------------------------------------------------------- lists and progress

	@Test
	void setsAreListedNewestFirstWithHowFarTheStudentHasGot() throws Exception {
		Session session = this.api.newUser();
		String[] first = linearSet(session);
		String[] second = linearSet(session);
		engineMarks("2 x + 5 = 15", "5", true, "x = 5");
		answer(session, first[0], first[1], "5").andExpect(status().isCreated());

		this.api.perform(get("/api/v1/practice/sets"), session)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalItems").value(2))
			.andExpect(jsonPath("$.data.items[0].id").value(second[0]))
			.andExpect(jsonPath("$.data.items[0].questionCount").value(2))
			.andExpect(jsonPath("$.data.items[0].solvedCount").value(0))
			.andExpect(jsonPath("$.data.items[0].questions").doesNotExist())
			.andExpect(jsonPath("$.data.items[1].id").value(first[0]))
			.andExpect(jsonPath("$.data.items[1].solvedCount").value(1));
	}

	@Test
	void progressCountsQuestionsAttemptsAndFirstTrySuccessesPerTopic() throws Exception {
		Session session = this.api.newUser();
		String[] ids = linearSet(session);
		// Question 1: wrong, then right. Question 2: right first time.
		engineMarks("2 x + 5 = 15", "4", false, "x = 5");
		engineMarks("2 x + 5 = 15", "5", true, "x = 5");
		engineMarks("3 x - 1 = 8", "3", true, "x = 3");
		answer(session, ids[0], ids[1], "4").andExpect(status().isCreated());
		answer(session, ids[0], ids[1], "5").andExpect(status().isCreated());
		answer(session, ids[0], ids[2], "3").andExpect(status().isCreated());
		// A second set that is not touched.
		linearSet(session);

		this.api.perform(get("/api/v1/practice/progress"), session)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.topics.length()").value(6))
			.andExpect(jsonPath("$.data.topics[0].topic").value("LINEAR_EQUATIONS"))
			.andExpect(jsonPath("$.data.topics[0].label").value("Linear equations"))
			.andExpect(jsonPath("$.data.topics[0].questions").value(4))
			.andExpect(jsonPath("$.data.topics[0].attempted").value(2))
			.andExpect(jsonPath("$.data.topics[0].solved").value(2))
			.andExpect(jsonPath("$.data.topics[0].solvedFirstTry").value(1))
			// Topics not started are listed with zeros.
			.andExpect(jsonPath("$.data.topics[1].topic").value("QUADRATIC_EQUATIONS"))
			.andExpect(jsonPath("$.data.topics[1].questions").value(0))
			.andExpect(jsonPath("$.data.questions").value(4))
			.andExpect(jsonPath("$.data.attempted").value(2))
			.andExpect(jsonPath("$.data.solved").value(2))
			.andExpect(jsonPath("$.data.solvedFirstTry").value(1));

		// Another user's progress is their own.
		this.api.perform(get("/api/v1/practice/progress"), this.api.newUser())
			.andExpect(jsonPath("$.data.questions").value(0));
	}

	@Test
	void deletingASetDeletesItsQuestionsAndAttempts() throws Exception {
		Session session = this.api.newUser();
		String[] ids = linearSet(session);
		engineMarks("2 x + 5 = 15", "5", true, "x = 5");
		answer(session, ids[0], ids[1], "5").andExpect(status().isCreated());

		this.api.perform(delete("/api/v1/practice/sets/" + ids[0]), session).andExpect(status().isNoContent());

		this.api.perform(get("/api/v1/practice/sets/" + ids[0]), session).andExpect(status().isNotFound());
		assertThat(storedAttempts(ids[1])).isZero();
		this.api.perform(get("/api/v1/practice/progress"), session).andExpect(jsonPath("$.data.questions").value(0));
	}

}
