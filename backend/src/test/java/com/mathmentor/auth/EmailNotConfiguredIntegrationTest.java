package com.mathmentor.auth;

import com.mathmentor.support.ApiIntegrationTest;
import com.mathmentor.support.ApiTestClient.Session;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The default configuration has no mail server. Accounts must work without one. */
class EmailNotConfiguredIntegrationTest extends ApiIntegrationTest {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void accountsWorkAndSayThatAddressesCannotBeConfirmed() throws Exception {
		Session session = this.api.newUser();

		this.api.perform(get("/api/v1/users/me"), session)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.emailVerification").value("UNAVAILABLE"));
		assertThat(this.jdbcTemplate.queryForObject("SELECT count(*) FROM email_tokens WHERE user_id = ?::uuid",
				Integer.class, session.userId()))
			.isZero();
	}

	@Test
	void askingForALinkReportsThatMailIsNotSetUp() throws Exception {
		Session session = this.api.newUser();

		this.api.postJson("/api/v1/auth/password-reset/request", """
				{"email": "%s"}""".formatted(session.email()))
			.andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.error.code").value("EMAIL_NOT_CONFIGURED"));
		this.api.perform(post("/api/v1/users/me/email-verification"), session)
			.andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.error.code").value("EMAIL_NOT_CONFIGURED"));
	}

}
