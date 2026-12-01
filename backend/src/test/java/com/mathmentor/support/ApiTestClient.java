package com.mathmentor.support;

import java.util.UUID;

import com.jayway.jsonpath.JsonPath;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Small helpers for calling the API through MockMvc in integration tests. */
public class ApiTestClient {

	public static final String PASSWORD = "correct horse battery";

	private final MockMvc mockMvc;

	public ApiTestClient(MockMvc mockMvc) {
		this.mockMvc = mockMvc;
	}

	/** Tokens returned by register, login or refresh. */
	public record Session(String accessToken, String refreshToken, String userId, String email) {

		public String bearer() {
			return "Bearer " + this.accessToken;
		}

	}

	public static String uniqueEmail() {
		return "student-" + UUID.randomUUID() + "@example.com";
	}

	public ResultActions postJson(String path, String json) throws Exception {
		return this.mockMvc.perform(MockMvcRequestBuilders.post(path).contentType(MediaType.APPLICATION_JSON).content(json));
	}

	public ResultActions perform(MockHttpServletRequestBuilder request, Session session) throws Exception {
		return this.mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, session.bearer()));
	}

	public ResultActions register(String email, String password, String displayName) throws Exception {
		return postJson("/api/v1/auth/register", """
				{"email": "%s", "password": "%s", "displayName": "%s"}""".formatted(email, password, displayName));
	}

	public ResultActions login(String email, String password) throws Exception {
		return postJson("/api/v1/auth/login", """
				{"email": "%s", "password": "%s"}""".formatted(email, password));
	}

	public ResultActions refresh(String refreshToken) throws Exception {
		return postJson("/api/v1/auth/refresh", """
				{"refreshToken": "%s"}""".formatted(refreshToken));
	}

	/** Registers a new account with a unique e-mail and returns its tokens. */
	public Session newUser() throws Exception {
		return session(register(uniqueEmail(), PASSWORD, "Test Student").andExpect(status().isCreated()).andReturn());
	}

	public static Session session(MvcResult result) throws Exception {
		String body = result.getResponse().getContentAsString();
		return new Session(JsonPath.read(body, "$.data.accessToken"), JsonPath.read(body, "$.data.refreshToken"),
				JsonPath.read(body, "$.data.user.id"), JsonPath.read(body, "$.data.user.email"));
	}

}
