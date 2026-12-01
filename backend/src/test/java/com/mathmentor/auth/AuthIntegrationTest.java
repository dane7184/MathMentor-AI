package com.mathmentor.auth;

import com.mathmentor.support.ApiIntegrationTest;
import com.mathmentor.support.ApiTestClient;
import com.mathmentor.support.ApiTestClient.Session;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthIntegrationTest extends ApiIntegrationTest {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void registerCreatesAnAccountAndSignsIn() throws Exception {
		String email = ApiTestClient.uniqueEmail();

		Session session = ApiTestClient
			.session(this.api.register(email.toUpperCase(), ApiTestClient.PASSWORD, "  Ada Lovelace ")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.success").value(true))
				.andExpect(jsonPath("$.data.tokenType").value("Bearer"))
				.andExpect(jsonPath("$.data.expiresIn").value(900))
				.andExpect(jsonPath("$.data.user.email").value(email))
				.andExpect(jsonPath("$.data.user.displayName").value("Ada Lovelace"))
				.andExpect(jsonPath("$.data.user.role").value("STUDENT"))
				.andExpect(jsonPath("$.data.user.passwordHash").doesNotExist())
				.andReturn());

		this.api.perform(get("/api/v1/users/me"), session)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.id").value(session.userId()))
			.andExpect(jsonPath("$.data.email").value(email));
	}

	@Test
	void passwordsAndRefreshTokensAreStoredOnlyAsHashes() throws Exception {
		Session session = this.api.newUser();

		String passwordHash = this.jdbcTemplate.queryForObject("SELECT password_hash FROM users WHERE id = ?::uuid",
				String.class, session.userId());
		String tokenHash = this.jdbcTemplate
			.queryForObject("SELECT token_hash FROM refresh_tokens WHERE user_id = ?::uuid", String.class, session.userId());

		assertThat(passwordHash).startsWith("$2").doesNotContain(ApiTestClient.PASSWORD);
		assertThat(tokenHash).hasSize(64).isNotEqualTo(session.refreshToken());
	}

	@Test
	void registerRejectsAnEmailThatIsTakenRegardlessOfCase() throws Exception {
		Session existing = this.api.newUser();

		this.api.register(existing.email().toUpperCase(), ApiTestClient.PASSWORD, "Someone Else")
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.success").value(false))
			.andExpect(jsonPath("$.error.code").value("EMAIL_TAKEN"));
	}

	@Test
	void registerReportsEachInvalidField() throws Exception {
		this.api.register("not-an-email", "short", " ")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.error.fields.email").value("Enter a valid e-mail address."))
			.andExpect(jsonPath("$.error.fields.password").value("Password must be between 8 and 72 characters."))
			.andExpect(jsonPath("$.error.fields.displayName").value("Display name is required."));
	}

	@Test
	void registerRejectsAPasswordLongerThanBcryptCanHash() throws Exception {
		// 30 characters, but 90 bytes in UTF-8.
		this.api.register(ApiTestClient.uniqueEmail(), "€".repeat(30), "Long Password")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("PASSWORD_TOO_LONG"));
	}

	@Test
	void loginReturnsTokensForTheRightPassword() throws Exception {
		Session registered = this.api.newUser();

		Session session = ApiTestClient.session(this.api.login(registered.email().toUpperCase(), ApiTestClient.PASSWORD)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.user.id").value(registered.userId()))
			.andReturn());

		this.api.perform(get("/api/v1/users/me"), session).andExpect(status().isOk());
	}

	@Test
	void loginGivesTheSameErrorForAWrongPasswordAndAnUnknownEmail() throws Exception {
		Session registered = this.api.newUser();

		this.api.login(registered.email(), "wrong password")
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"))
			.andExpect(jsonPath("$.error.message").value("E-mail or password is incorrect."));
		this.api.login(ApiTestClient.uniqueEmail(), ApiTestClient.PASSWORD)
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"))
			.andExpect(jsonPath("$.error.message").value("E-mail or password is incorrect."));
		this.api.login(registered.email(), "x".repeat(200))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"));
	}

	@Test
	void refreshIssuesANewPairAndTheOldRefreshTokenStopsWorking() throws Exception {
		Session first = this.api.newUser();

		Session second = ApiTestClient
			.session(this.api.refresh(first.refreshToken()).andExpect(status().isOk()).andReturn());

		assertThat(second.refreshToken()).isNotEqualTo(first.refreshToken());
		assertThat(second.accessToken()).isNotEqualTo(first.accessToken());
		this.api.perform(get("/api/v1/users/me"), second).andExpect(status().isOk());
	}

	@Test
	void reusingARefreshTokenEndsEverySessionOfThatUser() throws Exception {
		Session first = this.api.newUser();
		Session second = ApiTestClient
			.session(this.api.refresh(first.refreshToken()).andExpect(status().isOk()).andReturn());

		// The first token was already used: someone has a copy.
		this.api.refresh(first.refreshToken())
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("INVALID_REFRESH_TOKEN"));

		// So the token that replaced it is revoked too.
		this.api.refresh(second.refreshToken())
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("INVALID_REFRESH_TOKEN"));
	}

	@Test
	void refreshRejectsUnknownAndExpiredTokens() throws Exception {
		this.api.refresh("not-a-real-token")
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("INVALID_REFRESH_TOKEN"));

		Session session = this.api.newUser();
		this.jdbcTemplate.update("UPDATE refresh_tokens SET expires_at = now() - interval '1 second' WHERE user_id = ?::uuid",
				session.userId());

		this.api.refresh(session.refreshToken())
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("INVALID_REFRESH_TOKEN"));
	}

	@Test
	void logoutRevokesTheRefreshTokenAndIsIdempotent() throws Exception {
		Session session = this.api.newUser();
		String body = """
				{"refreshToken": "%s"}""".formatted(session.refreshToken());

		this.api.postJson("/api/v1/auth/logout", body).andExpect(status().isNoContent());
		this.api.postJson("/api/v1/auth/logout", body).andExpect(status().isNoContent());

		this.api.refresh(session.refreshToken()).andExpect(status().isUnauthorized());
	}

	@Test
	void protectedEndpointsRequireAValidAccessToken() throws Exception {
		this.mockMvc.perform(get("/api/v1/users/me"))
			.andExpect(status().isUnauthorized())
			.andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
			.andExpect(jsonPath("$.success").value(false))
			.andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));

		Session session = this.api.newUser();
		String tampered = session.accessToken().substring(0, session.accessToken().length() - 4) + "AAAA";

		this.mockMvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + tampered))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
		// A refresh token is not an access token.
		this.mockMvc
			.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + session.refreshToken()))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void anAccessTokenStopsWorkingOnceTheAccountIsDeleted() throws Exception {
		Session session = this.api.newUser();
		this.jdbcTemplate.update("DELETE FROM users WHERE id = ?::uuid", session.userId());

		this.api.perform(get("/api/v1/users/me"), session)
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
	}

	@Test
	void profileCanBeUpdated() throws Exception {
		Session session = this.api.newUser();

		this.api
			.perform(patch("/api/v1/users/me").contentType(MediaType.APPLICATION_JSON).content("""
					{"displayName": "  Grace Hopper  "}"""), session)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.displayName").value("Grace Hopper"));
		this.api.perform(get("/api/v1/users/me"), session)
			.andExpect(jsonPath("$.data.displayName").value("Grace Hopper"));

		this.api
			.perform(patch("/api/v1/users/me").contentType(MediaType.APPLICATION_JSON).content("""
					{"displayName": ""}"""), session)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.fields.displayName").exists());
	}

	@Test
	void publicEndpointsNeedNoToken() throws Exception {
		this.mockMvc.perform(get("/api/v1/system/status")).andExpect(status().isOk());
		this.mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
	}

}
