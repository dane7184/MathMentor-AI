package com.mathmentor.solution;

import java.util.List;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
import com.mathmentor.mathengine.MathEngineClient;
import com.mathmentor.mathengine.MathEngineComputation;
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
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The solutions API with the math engine replaced by a mock. The engine itself is tested
 * in its own project, and the wire format in MathEngineClientTest.
 */
class SolutionIntegrationTest extends ApiIntegrationTest {

	private static final MathEngineComputation LINEAR = new MathEngineComputation("solve", "2 x + 5 = 15", "x", "x = 5",
			true, "The solution satisfies the original equation when substituted back in.",
			List.of(new MathEngineComputation.Step("Subtract 5 from both sides.", "2 x = 10", true),
					new MathEngineComputation.Step("Divide both sides by 2.", "x = 5", true)));

	@MockitoBean
	MathEngineClient mathEngine;

	@Autowired
	JdbcTemplate jdbcTemplate;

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

	private ResultActions solve(Session session, String problemId, String json) throws Exception {
		return this.api.perform(post("/api/v1/problems/" + problemId + "/solutions")
			.contentType(MediaType.APPLICATION_JSON)
			.content(json), session);
	}

	private int storedSolutions(String problemId) {
		return this.jdbcTemplate.queryForObject("SELECT count(*) FROM solutions WHERE problem_id = ?::uuid",
				Integer.class, problemId);
	}

	@Test
	void createSendsTheProblemToTheEngineAndStoresWhatComesBack() throws Exception {
		Session session = this.api.newUser();
		String problemId = createProblem(session, "2x+5=15");
		given(this.mathEngine.compute(MathOperation.SOLVE, "2x+5=15", null)).willReturn(LINEAR);

		String body = solve(session, problemId, """
				{"operation": "SOLVE"}""").andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.problemId").value(problemId))
			.andExpect(jsonPath("$.data.operation").value("SOLVE"))
			.andExpect(jsonPath("$.data.status").value("COMPLETED"))
			.andExpect(jsonPath("$.data.inputLatex").value("2 x + 5 = 15"))
			.andExpect(jsonPath("$.data.variable").value("x"))
			.andExpect(jsonPath("$.data.resultLatex").value("x = 5"))
			.andExpect(jsonPath("$.data.verified").value(true))
			.andExpect(jsonPath("$.data.verification")
				.value("The solution satisfies the original equation when substituted back in."))
			.andExpect(jsonPath("$.data.steps.length()").value(2))
			.andExpect(jsonPath("$.data.steps[0].number").value(1))
			.andExpect(jsonPath("$.data.steps[0].description").value("Subtract 5 from both sides."))
			.andExpect(jsonPath("$.data.steps[0].expressionLatex").value("2 x = 10"))
			.andExpect(jsonPath("$.data.steps[0].verified").value(true))
			.andExpect(jsonPath("$.data.steps[1].number").value(2))
			.andExpect(jsonPath("$.data.steps[1].expressionLatex").value("x = 5"))
			.andExpect(jsonPath("$.data.concepts.length()").value(0))
			.andReturn()
			.getResponse()
			.getContentAsString();
		String solutionId = JsonPath.read(body, "$.data.id");

		// Read back from the database, not from the object that was just built.
		this.api.perform(get("/api/v1/problems/" + problemId + "/solutions/" + solutionId), session)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.id").value(solutionId))
			.andExpect(jsonPath("$.data.resultLatex").value("x = 5"))
			.andExpect(jsonPath("$.data.steps[0].description").value("Subtract 5 from both sides."))
			.andExpect(jsonPath("$.data.steps[1].expressionLatex").value("x = 5"));
	}

	@Test
	void anUnverifiedResultIsStoredAsUnverified() throws Exception {
		Session session = this.api.newUser();
		String problemId = createProblem(session, "x");
		given(this.mathEngine.compute(any(), any(), any())).willReturn(new MathEngineComputation("evaluate", "x", null,
				"x", false, "No independent check applies.",
				List.of(new MathEngineComputation.Step("Evaluate.", "x", false))));

		solve(session, problemId, """
				{"operation": "EVALUATE"}""").andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.verified").value(false))
			.andExpect(jsonPath("$.data.verification").value("No independent check applies."))
			.andExpect(jsonPath("$.data.steps[0].verified").value(false))
			.andExpect(jsonPath("$.data.variable").doesNotExist());
	}

	@Test
	void createPassesTheChosenVariableToTheEngine() throws Exception {
		Session session = this.api.newUser();
		String problemId = createProblem(session, "a+b=3");
		given(this.mathEngine.compute(MathOperation.SOLVE, "a+b=3", "b")).willReturn(
				new MathEngineComputation("solve", "a + b = 3", "b", "b = 3 - a", true, "Substituted.", List.of()));

		solve(session, problemId, """
				{"operation": "SOLVE", "variable": "b"}""").andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.variable").value("b"))
			.andExpect(jsonPath("$.data.resultLatex").value("b = 3 - a"));
	}

	@Test
	void aProblemTheEngineRejectsIsReportedWithItsCodeAndNotStored() throws Exception {
		Session session = this.api.newUser();
		String problemId = createProblem(session, "x^2-5x+6");
		given(this.mathEngine.compute(any(), any(), any()))
			.willThrow(new MathEngineRejectedException("NOT_AN_EQUATION", "There is nothing to solve."));

		solve(session, problemId, """
				{"operation": "SOLVE"}""").andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.success").value(false))
			.andExpect(jsonPath("$.error.code").value("NOT_AN_EQUATION"))
			.andExpect(jsonPath("$.error.message").value("There is nothing to solve."));

		assertThat(storedSolutions(problemId)).isZero();
	}

	@Test
	void anUnavailableEngineIsReportedAs503AndNothingIsStored() throws Exception {
		Session session = this.api.newUser();
		String problemId = createProblem(session, "x=1");
		given(this.mathEngine.compute(any(), any(), any()))
			.willThrow(new MathEngineUnavailableException("connection refused", null));

		solve(session, problemId, """
				{"operation": "SOLVE"}""").andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.error.code").value("MATH_ENGINE_UNAVAILABLE"))
			.andExpect(jsonPath("$.error.message").value("The math engine is not available right now. Try again in a moment."));

		assertThat(storedSolutions(problemId)).isZero();
	}

	@Test
	void createValidatesTheRequestBeforeCallingTheEngine() throws Exception {
		Session session = this.api.newUser();
		String problemId = createProblem(session, "x=1");

		solve(session, problemId, "{}").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.fields.operation").value("Operation is required."));
		solve(session, problemId, """
				{"operation": "DESTROY"}""").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("MALFORMED_REQUEST"));
		solve(session, problemId, """
				{"operation": "SOLVE", "variable": "x; DROP"}""").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.fields.variable").exists());

		verify(this.mathEngine, never()).compute(any(), any(), any());
	}

	@Test
	void listReturnsTheSolutionsOfAProblemNewestFirst() throws Exception {
		Session session = this.api.newUser();
		String problemId = createProblem(session, "x^2-5x+6");
		given(this.mathEngine.compute(MathOperation.FACTOR, "x^2-5x+6", null)).willReturn(new MathEngineComputation(
				"factor", "x^{2} - 5 x + 6", null, "(x - 3)(x - 2)", true, "Equal at 8 values.",
				List.of(new MathEngineComputation.Step("Factor the expression.", "(x - 3)(x - 2)", true))));
		given(this.mathEngine.compute(MathOperation.DIFFERENTIATE, "x^2-5x+6", null))
			.willReturn(new MathEngineComputation("differentiate", "\\frac{d}{d x} x^{2} - 5 x + 6", "x", "2 x - 5", true,
					"Matches a numerical derivative.",
					List.of(new MathEngineComputation.Step("Differentiate with respect to x.", "2 x - 5", true))));

		solve(session, problemId, """
				{"operation": "FACTOR"}""").andExpect(status().isCreated());
		solve(session, problemId, """
				{"operation": "DIFFERENTIATE"}""").andExpect(status().isCreated());

		this.api.perform(get("/api/v1/problems/" + problemId + "/solutions"), session)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.length()").value(2))
			.andExpect(jsonPath("$.data[0].operation").value("DIFFERENTIATE"))
			.andExpect(jsonPath("$.data[0].steps.length()").value(1))
			.andExpect(jsonPath("$.data[1].operation").value("FACTOR"))
			.andExpect(jsonPath("$.data[1].steps[0].description").value("Factor the expression."));
	}

	@Test
	void solutionsOfAnotherUsersProblemCannotBeCreatedOrRead() throws Exception {
		Session owner = this.api.newUser();
		Session other = this.api.newUser();
		String problemId = createProblem(owner, "2x+5=15");
		given(this.mathEngine.compute(any(), any(), any())).willReturn(LINEAR);
		String body = solve(owner, problemId, """
				{"operation": "SOLVE"}""").andReturn().getResponse().getContentAsString();
		String solutionId = JsonPath.read(body, "$.data.id");
		String othersProblemId = createProblem(other, "x=1");

		solve(other, problemId, """
				{"operation": "SOLVE"}""").andExpect(status().isNotFound());
		this.api.perform(get("/api/v1/problems/" + problemId + "/solutions"), other).andExpect(status().isNotFound());
		this.api.perform(get("/api/v1/problems/" + problemId + "/solutions/" + solutionId), other)
			.andExpect(status().isNotFound());
		// A real solution id cannot be reached through a problem it does not belong to.
		this.api.perform(get("/api/v1/problems/" + othersProblemId + "/solutions/" + solutionId), other)
			.andExpect(status().isNotFound());

		assertThat(storedSolutions(problemId)).isEqualTo(1);
	}

	@Test
	void unknownSolutionsAndUnauthenticatedCallsAreRejected() throws Exception {
		Session session = this.api.newUser();
		String problemId = createProblem(session, "x=1");

		this.api.perform(get("/api/v1/problems/" + problemId + "/solutions/" + UUID.randomUUID()), session)
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
		this.api.perform(get("/api/v1/problems/" + problemId + "/solutions"), session)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.length()").value(0));
		this.mockMvc.perform(get("/api/v1/problems/" + problemId + "/solutions")).andExpect(status().isUnauthorized());
		this.mockMvc.perform(post("/api/v1/problems/" + problemId + "/solutions").contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"operation": "SOLVE"}""")).andExpect(status().isUnauthorized());
	}

	@Test
	void deletingAProblemDeletesItsSolutions() throws Exception {
		Session session = this.api.newUser();
		String problemId = createProblem(session, "2x+5=15");
		given(this.mathEngine.compute(any(), any(), any())).willReturn(LINEAR);
		solve(session, problemId, """
				{"operation": "SOLVE"}""").andExpect(status().isCreated());

		this.api.perform(delete("/api/v1/problems/" + problemId), session).andExpect(status().isNoContent());

		assertThat(storedSolutions(problemId)).isZero();
		assertThat(this.jdbcTemplate.queryForObject("SELECT count(*) FROM solution_steps s WHERE NOT EXISTS "
				+ "(SELECT 1 FROM solutions WHERE id = s.solution_id)", Integer.class))
			.isZero();
	}

}
