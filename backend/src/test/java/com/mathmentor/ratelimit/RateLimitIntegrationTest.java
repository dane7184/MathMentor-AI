package com.mathmentor.ratelimit;

import java.util.List;

import com.jayway.jsonpath.JsonPath;
import com.mathmentor.mathengine.MathEngineClient;
import com.mathmentor.mathengine.MathEngineComputation;
import com.mathmentor.mathengine.MathEnginePlot;
import com.mathmentor.support.ApiIntegrationTest;
import com.mathmentor.support.ApiTestClient;
import com.mathmentor.support.ApiTestClient.Session;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Rate limiting with small limits. Each test uses its own client address or its own user,
 * because the counts are shared by the whole application context.
 */
@TestPropertySource(properties = { "mathmentor.rate-limit.enabled=true", "mathmentor.rate-limit.auth-per-minute=3",
		"mathmentor.rate-limit.ai-per-minute=2", "mathmentor.rate-limit.compute-per-minute=4" })
class RateLimitIntegrationTest extends ApiIntegrationTest {

	@MockitoBean
	MathEngineClient mathEngine;

	private ResultActions loginFrom(String address) throws Exception {
		return this.mockMvc.perform(post("/api/v1/auth/login").with((request) -> {
			request.setRemoteAddr(address);
			return request;
		}).contentType(MediaType.APPLICATION_JSON).content("""
				{"email": "nobody@example.com", "password": "wrong password"}"""));
	}

	/** Registers from a given address, so registering does not use up another test's limit. */
	private Session userFrom(String address) throws Exception {
		return ApiTestClient.session(this.mockMvc.perform(post("/api/v1/auth/register").with((request) -> {
			request.setRemoteAddr(address);
			return request;
		}).contentType(MediaType.APPLICATION_JSON).content("""
				{"email": "%s", "password": "%s", "displayName": "Limited"}""".formatted(ApiTestClient.uniqueEmail(),
				ApiTestClient.PASSWORD))).andExpect(status().isCreated()).andReturn());
	}

	private ResultActions plot(Session session) throws Exception {
		return this.api.perform(post("/api/v1/graphs/plot").contentType(MediaType.APPLICATION_JSON).content("""
				{"latex": "x"}"""), session);
	}

	@Test
	void signInIsLimitedPerClientAddress() throws Exception {
		for (int attempt = 1; attempt <= 3; attempt++) {
			loginFrom("203.0.113.10").andExpect(status().isUnauthorized());
		}

		loginFrom("203.0.113.10").andExpect(status().isTooManyRequests())
			.andExpect(header().exists(HttpHeaders.RETRY_AFTER))
			.andExpect(jsonPath("$.success").value(false))
			.andExpect(jsonPath("$.error.code").value("RATE_LIMITED"));
		// Registration and refresh share the same allowance.
		this.mockMvc.perform(post("/api/v1/auth/refresh").with((request) -> {
			request.setRemoteAddr("203.0.113.10");
			return request;
		}).contentType(MediaType.APPLICATION_JSON).content("""
				{"refreshToken": "x"}""")).andExpect(status().isTooManyRequests());

		// Another address is unaffected.
		loginFrom("203.0.113.11").andExpect(status().isUnauthorized());
	}

	@Test
	void mathEngineEndpointsAreLimitedPerUser() throws Exception {
		given(this.mathEngine.plot(anyString(), anyDouble(), anyDouble(), anyInt()))
			.willReturn(new MathEnginePlot("x", "x", List.of(List.of(0.0, 0.0))));
		Session first = userFrom("203.0.113.20");
		Session second = userFrom("203.0.113.21");

		for (int request = 1; request <= 4; request++) {
			plot(first).andExpect(status().isOk());
		}
		plot(first).andExpect(status().isTooManyRequests())
			.andExpect(jsonPath("$.error.code").value("RATE_LIMITED"))
			.andExpect(header().exists(HttpHeaders.RETRY_AFTER));

		// The limit is the user's own, and reading is never limited.
		plot(second).andExpect(status().isOk());
		for (int request = 0; request < 10; request++) {
			this.api.perform(get("/api/v1/problems"), first).andExpect(status().isOk());
		}
	}

	@Test
	void solvingCountsAgainstTheSameAllowanceAsOtherEngineCalls() throws Exception {
		given(this.mathEngine.compute(any(), any(), any()))
			.willReturn(new MathEngineComputation("solve", "x = 1", "x", "x = 1", true, "ok", List.of()));
		Session session = userFrom("203.0.113.30");
		String body = this.api
			.perform(post("/api/v1/problems").contentType(MediaType.APPLICATION_JSON).content("""
					{"inputLatex": "x=1"}"""), session)
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		String solutions = "/api/v1/problems/" + JsonPath.<String>read(body, "$.data.id") + "/solutions";

		for (int request = 1; request <= 4; request++) {
			this.api.perform(post(solutions).contentType(MediaType.APPLICATION_JSON).content("""
					{"operation": "SOLVE"}"""), session).andExpect(status().isCreated());
		}
		this.api.perform(post(solutions).contentType(MediaType.APPLICATION_JSON).content("""
				{"operation": "SOLVE"}"""), session).andExpect(status().isTooManyRequests());
		// Creating a problem does not call the engine and is not limited.
		this.api.perform(post("/api/v1/problems").contentType(MediaType.APPLICATION_JSON).content("""
				{"inputLatex": "x=2"}"""), session).andExpect(status().isCreated());
	}

	@Test
	void languageModelEndpointsHaveTheirOwnSmallerAllowance() throws Exception {
		Session session = userFrom("203.0.113.40");
		String body = this.api
			.perform(post("/api/v1/tutor/sessions").contentType(MediaType.APPLICATION_JSON).content("{}"), session)
			.andReturn()
			.getResponse()
			.getContentAsString();
		String messages = "/api/v1/tutor/sessions/" + JsonPath.<String>read(body, "$.data.id") + "/messages";

		// No model is configured, so allowed requests answer 503; what matters is when 429 starts.
		for (int request = 1; request <= 2; request++) {
			this.api.perform(post(messages).contentType(MediaType.APPLICATION_JSON).content("""
					{"content": "Hello"}"""), session).andExpect(status().isServiceUnavailable());
		}
		this.api.perform(post(messages).contentType(MediaType.APPLICATION_JSON).content("""
				{"content": "Hello"}"""), session).andExpect(status().isTooManyRequests());
		// Image uploads share that allowance.
		this.mockMvc
			.perform(multipart("/api/v1/images").file(new MockMultipartFile("file", "a.png", "image/png", new byte[] { 1 }))
				.header(HttpHeaders.AUTHORIZATION, session.bearer()))
			.andExpect(status().isTooManyRequests());
	}

	@Test
	void unauthenticatedCallsToLimitedEndpointsAreRejectedAsUnauthenticated() throws Exception {
		for (int request = 0; request < 8; request++) {
			this.mockMvc.perform(MockMvcRequestBuilders.post("/api/v1/graphs/plot")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"latex": "x"}"""))
				.andExpect(status().isUnauthorized());
		}
	}

}
