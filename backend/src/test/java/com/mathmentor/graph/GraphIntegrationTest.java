package com.mathmentor.graph;

import java.util.Arrays;
import java.util.List;

import com.mathmentor.mathengine.MathEngineClient;
import com.mathmentor.mathengine.MathEnginePlot;
import com.mathmentor.mathengine.MathEngineRejectedException;
import com.mathmentor.mathengine.MathEngineUnavailableException;
import com.mathmentor.support.ApiIntegrationTest;
import com.mathmentor.support.ApiTestClient.Session;
import org.junit.jupiter.api.Test;

import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The graph API with the math engine replaced by a mock. */
class GraphIntegrationTest extends ApiIntegrationTest {

	@MockitoBean
	MathEngineClient mathEngine;

	private ResultActions plot(Session session, String json) throws Exception {
		return this.api.perform(post("/api/v1/graphs/plot").contentType(MediaType.APPLICATION_JSON).content(json),
				session);
	}

	@Test
	void plotReturnsTheEnginesPointsIncludingGaps() throws Exception {
		given(this.mathEngine.plot("\\frac{1}{x}", -1, 1, 3)).willReturn(new MathEnginePlot("\\frac{1}{x}", "x",
				List.of(List.of(-1.0, -1.0), Arrays.asList(0.0, null), List.of(1.0, 1.0))));

		plot(this.api.newUser(), """
				{"latex": " \\\\frac{1}{x} ", "xMin": -1, "xMax": 1, "points": 3}""").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.inputLatex").value("\\frac{1}{x}"))
			.andExpect(jsonPath("$.data.variable").value("x"))
			.andExpect(jsonPath("$.data.xMin").value(-1.0))
			.andExpect(jsonPath("$.data.xMax").value(1.0))
			.andExpect(jsonPath("$.data.points.length()").value(3))
			.andExpect(jsonPath("$.data.points[0][0]").value(-1.0))
			.andExpect(jsonPath("$.data.points[0][1]").value(-1.0))
			.andExpect(jsonPath("$.data.points[1][0]").value(0.0))
			.andExpect(jsonPath("$.data.points[1][1]").isEmpty())
			.andExpect(jsonPath("$.data.points[2][1]").value(1.0));
	}

	@Test
	void plotUsesAStandardRangeWhenNoneIsGiven() throws Exception {
		given(this.mathEngine.plot("x^2", -10, 10, 300))
			.willReturn(new MathEnginePlot("x^{2}", "x", List.of(List.of(-10.0, 100.0), List.of(10.0, 100.0))));

		plot(this.api.newUser(), """
				{"latex": "x^2"}""").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.xMin").value(-10.0))
			.andExpect(jsonPath("$.data.xMax").value(10.0));

		verify(this.mathEngine).plot("x^2", -10, 10, 300);
	}

	@Test
	void plotReportsWhatTheEngineCannotPlotAndEngineOutages() throws Exception {
		Session session = this.api.newUser();
		given(this.mathEngine.plot(anyString(), anyDouble(), anyDouble(), anyInt()))
			.willThrow(new MathEngineRejectedException("NOT_AN_EXPRESSION", "Only an expression can be plotted."));
		plot(session, """
				{"latex": "x=1"}""").andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.error.code").value("NOT_AN_EXPRESSION"));
	}

	@Test
	void plotReportsAnUnavailableEngine() throws Exception {
		given(this.mathEngine.plot(anyString(), anyDouble(), anyDouble(), anyInt()))
			.willThrow(new MathEngineUnavailableException("down", null));

		plot(this.api.newUser(), """
				{"latex": "x"}""").andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.error.code").value("MATH_ENGINE_UNAVAILABLE"));
	}

	@Test
	void plotValidatesTheRequestAndNeedsAuthentication() throws Exception {
		Session session = this.api.newUser();

		plot(session, "{}").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.fields.latex").value("The expression is required."));
		plot(session, """
				{"latex": "x", "points": 5000}""").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.fields.points").value("Ask for at most 1000 points."));
		plot(session, """
				{"latex": "x", "points": 1}""").andExpect(status().isBadRequest());
		this.mockMvc.perform(post("/api/v1/graphs/plot").contentType(MediaType.APPLICATION_JSON).content("""
				{"latex": "x"}""")).andExpect(status().isUnauthorized());

		verify(this.mathEngine, never()).plot(anyString(), anyDouble(), anyDouble(), anyInt());
	}

}
