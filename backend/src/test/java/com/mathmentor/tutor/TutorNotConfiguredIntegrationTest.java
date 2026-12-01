package com.mathmentor.tutor;

import com.jayway.jsonpath.JsonPath;
import com.mathmentor.support.ApiIntegrationTest;
import com.mathmentor.support.ApiTestClient.Session;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The default configuration has no language model. The rest of the API must not care. */
class TutorNotConfiguredIntegrationTest extends ApiIntegrationTest {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void sendingAMessageReportsThatTheTutorIsNotSetUpAndStoresNothing() throws Exception {
		Session session = this.api.newUser();
		String body = this.api
			.perform(post("/api/v1/tutor/sessions").contentType(MediaType.APPLICATION_JSON).content("{}"), session)
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		String sessionId = JsonPath.read(body, "$.data.id");

		this.api
			.perform(post("/api/v1/tutor/sessions/" + sessionId + "/messages").contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"content": "Hello"}"""), session)
			.andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.success").value(false))
			.andExpect(jsonPath("$.error.code").value("AI_NOT_CONFIGURED"));

		assertThat(this.jdbcTemplate.queryForObject("SELECT count(*) FROM chat_messages WHERE session_id = ?::uuid",
				Integer.class, sessionId))
			.isZero();
		// Sessions themselves do not need the model.
		this.api.perform(get("/api/v1/tutor/sessions/" + sessionId), session)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.messages.length()").value(0));
	}

}
