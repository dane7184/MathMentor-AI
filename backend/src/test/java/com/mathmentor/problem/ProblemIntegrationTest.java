package com.mathmentor.problem;

import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
import com.mathmentor.support.ApiIntegrationTest;
import com.mathmentor.support.ApiTestClient.Session;
import org.junit.jupiter.api.Test;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProblemIntegrationTest extends ApiIntegrationTest {

	private ResultActions create(Session session, String json) throws Exception {
		return this.api.perform(post("/api/v1/problems").contentType(MediaType.APPLICATION_JSON).content(json),
				session);
	}

	private String createAndGetId(Session session, String latex) throws Exception {
		String body = create(session, """
				{"inputLatex": "%s"}""".formatted(latex)).andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return JsonPath.read(body, "$.data.id");
	}

	@Test
	void createStoresTheProblemAndReturnsIt() throws Exception {
		Session session = this.api.newUser();

		String body = create(session, """
				{"inputLatex": "  \\\\frac{x^2-1}{x-1}  ", "title": " Simplify "}""").andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.inputLatex").value("\\frac{x^2-1}{x-1}"))
			.andExpect(jsonPath("$.data.title").value("Simplify"))
			.andExpect(jsonPath("$.data.source").value("TYPED"))
			.andExpect(jsonPath("$.data.topic").doesNotExist())
			.andExpect(jsonPath("$.data.createdAt").exists())
			.andReturn()
			.getResponse()
			.getContentAsString();
		String id = JsonPath.read(body, "$.data.id");

		this.api.perform(get("/api/v1/problems/" + id), session)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.id").value(id))
			.andExpect(jsonPath("$.data.inputLatex").value("\\frac{x^2-1}{x-1}"));
	}

	@Test
	void createRejectsMissingAndOversizedInput() throws Exception {
		Session session = this.api.newUser();

		create(session, """
				{"inputLatex": "   "}""").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.error.fields.inputLatex").value("The problem is required."));
		create(session, """
				{"inputLatex": "%s"}""".formatted("x".repeat(4001))).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.fields.inputLatex").exists());
		create(session, "{not json").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("MALFORMED_REQUEST"));
	}

	@Test
	void listReturnsOnlyTheCallersProblemsNewestFirstInPages() throws Exception {
		Session owner = this.api.newUser();
		Session other = this.api.newUser();
		createAndGetId(owner, "x=1");
		createAndGetId(owner, "x=2");
		String newest = createAndGetId(owner, "x=3");
		createAndGetId(other, "y=1");

		this.api.perform(get("/api/v1/problems").param("size", "2"), owner)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items.length()").value(2))
			.andExpect(jsonPath("$.data.items[0].id").value(newest))
			.andExpect(jsonPath("$.data.items[1].inputLatex").value("x=2"))
			.andExpect(jsonPath("$.data.page").value(0))
			.andExpect(jsonPath("$.data.size").value(2))
			.andExpect(jsonPath("$.data.totalItems").value(3))
			.andExpect(jsonPath("$.data.totalPages").value(2));
		this.api.perform(get("/api/v1/problems").param("size", "2").param("page", "1"), owner)
			.andExpect(jsonPath("$.data.items.length()").value(1))
			.andExpect(jsonPath("$.data.items[0].inputLatex").value("x=1"));
	}

	@Test
	void listClampsOutOfRangePagingAndRejectsNonNumbers() throws Exception {
		Session session = this.api.newUser();

		this.api.perform(get("/api/v1/problems").param("size", "100000").param("page", "-3"), session)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.size").value(100))
			.andExpect(jsonPath("$.data.page").value(0))
			.andExpect(jsonPath("$.data.items.length()").value(0));
		this.api.perform(get("/api/v1/problems").param("size", "many"), session)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_PARAMETER"));
	}

	@Test
	void anotherUsersProblemLooksLikeItDoesNotExist() throws Exception {
		Session owner = this.api.newUser();
		Session other = this.api.newUser();
		String id = createAndGetId(owner, "x=1");

		this.api.perform(get("/api/v1/problems/" + id), other)
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
		this.api.perform(delete("/api/v1/problems/" + id), other).andExpect(status().isNotFound());

		this.api.perform(get("/api/v1/problems/" + id), owner).andExpect(status().isOk());
	}

	@Test
	void deleteRemovesTheProblem() throws Exception {
		Session session = this.api.newUser();
		String id = createAndGetId(session, "x=1");

		this.api.perform(delete("/api/v1/problems/" + id), session).andExpect(status().isNoContent());

		this.api.perform(get("/api/v1/problems/" + id), session).andExpect(status().isNotFound());
		this.api.perform(delete("/api/v1/problems/" + id), session).andExpect(status().isNotFound());
	}

	@Test
	void unknownAndMalformedIdsAreReportedClearly() throws Exception {
		Session session = this.api.newUser();

		this.api.perform(get("/api/v1/problems/" + UUID.randomUUID()), session).andExpect(status().isNotFound());
		this.api.perform(get("/api/v1/problems/not-a-uuid"), session)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_PARAMETER"));
	}

	@Test
	void problemsRequireAuthentication() throws Exception {
		this.mockMvc.perform(get("/api/v1/problems")).andExpect(status().isUnauthorized());
		this.mockMvc.perform(post("/api/v1/problems").contentType(MediaType.APPLICATION_JSON).content("""
				{"inputLatex": "x=1"}""")).andExpect(status().isUnauthorized());
	}

	@Test
	void unknownPathsAndWrongMethodsUseTheErrorEnvelope() throws Exception {
		Session session = this.api.newUser();

		this.api.perform(get("/api/v1/does-not-exist"), session)
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.success").value(false))
			.andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
		this.api.perform(delete("/api/v1/problems"), session)
			.andExpect(status().isMethodNotAllowed())
			.andExpect(jsonPath("$.error.code").value("METHOD_NOT_ALLOWED"));
	}

}
