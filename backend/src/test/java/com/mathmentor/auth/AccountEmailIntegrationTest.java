package com.mathmentor.auth;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.mathmentor.mail.Mailer;
import com.mathmentor.support.ApiIntegrationTest;
import com.mathmentor.support.ApiTestClient;
import com.mathmentor.support.ApiTestClient.Session;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Password reset and address verification, with the mail server replaced by a mock. */
@TestPropertySource(properties = { "mathmentor.mail.host=mail.test", "mathmentor.mail.from=no-reply@mathmentor.test",
		"mathmentor.mail.app-url=https://app.test/" })
class AccountEmailIntegrationTest extends ApiIntegrationTest {

	private static final String NEW_PASSWORD = "a different passphrase";

	/** Messages are sent on another thread; wait this long for one to arrive. */
	private static final int WAIT_MILLIS = 5000;

	@MockitoBean
	Mailer mailer;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void registeringSendsALinkThatConfirmsTheAddress() throws Exception {
		Session session = this.api.newUser();
		this.api.perform(get("/api/v1/users/me"), session)
			.andExpect(jsonPath("$.data.emailVerification").value("PENDING"));

		String token = tokenFrom(mailTo(session.email(), "Confirm"), "https://app.test/verify-email?token=");
		confirmEmail(token).andExpect(status().isNoContent());

		this.api.perform(get("/api/v1/users/me"), session)
			.andExpect(jsonPath("$.data.emailVerification").value("VERIFIED"));
		// A link works once.
		confirmEmail(token).andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("INVALID_LINK"));
	}

	@Test
	void theLinkIsStoredOnlyAsAHash() throws Exception {
		Session session = this.api.newUser();
		String token = tokenFrom(mailTo(session.email(), "Confirm"), "/verify-email?token=");

		String stored = this.jdbcTemplate.queryForObject("SELECT token_hash FROM email_tokens WHERE user_id = ?::uuid",
				String.class, session.userId());
		assertThat(stored).hasSize(64).isNotEqualTo(token);
	}

	@Test
	void aResetLinkSetsANewPasswordAndEndsEverySession() throws Exception {
		Session session = this.api.newUser();
		requestReset(session.email()).andExpect(status().isNoContent());
		String token = tokenFrom(mailTo(session.email(), "Reset"), "https://app.test/reset-password?token=");

		confirmReset(token, NEW_PASSWORD).andExpect(status().isNoContent());

		this.api.login(session.email(), ApiTestClient.PASSWORD).andExpect(status().isUnauthorized());
		this.api.refresh(session.refreshToken()).andExpect(status().isUnauthorized());
		// Following the link also proved the address.
		this.api.login(session.email(), NEW_PASSWORD)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.user.emailVerification").value("VERIFIED"));
		// A link works once.
		confirmReset(token, "yet another passphrase").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_LINK"));
		this.api.login(session.email(), NEW_PASSWORD).andExpect(status().isOk());
	}

	@Test
	void anUnknownAddressGetsTheSameAnswerAndNoMail() throws Exception {
		String email = ApiTestClient.uniqueEmail();
		requestReset(email).andExpect(status().isNoContent());

		verify(this.mailer, after(500).never()).send(eq(email), anyString(), anyString());
	}

	@Test
	void anExpiredResetLinkIsRefused() throws Exception {
		Session session = this.api.newUser();
		requestReset(session.email());
		String token = tokenFrom(mailTo(session.email(), "Reset"), "/reset-password?token=");
		this.jdbcTemplate.update(
				"UPDATE email_tokens SET expires_at = now() - interval '1 second' WHERE user_id = ?::uuid AND purpose = 'PASSWORD_RESET'",
				session.userId());

		confirmReset(token, NEW_PASSWORD).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_LINK"));
		this.api.login(session.email(), ApiTestClient.PASSWORD).andExpect(status().isOk());
	}

	@Test
	void aVerificationLinkCannotResetAPassword() throws Exception {
		Session session = this.api.newUser();
		String token = tokenFrom(mailTo(session.email(), "Confirm"), "/verify-email?token=");

		confirmReset(token, NEW_PASSWORD).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_LINK"));
		this.api.login(session.email(), ApiTestClient.PASSWORD).andExpect(status().isOk());
	}

	@Test
	void aNewPasswordMustBeLongEnough() throws Exception {
		Session session = this.api.newUser();
		requestReset(session.email());
		String token = tokenFrom(mailTo(session.email(), "Reset"), "/reset-password?token=");

		confirmReset(token, "short").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.error.fields.password").exists());
		// The link was not used up by the failed attempt.
		confirmReset(token, NEW_PASSWORD).andExpect(status().isNoContent());
	}

	@Test
	void aSecondRequestWithinAMinuteSendsNothing() throws Exception {
		Session session = this.api.newUser();
		requestReset(session.email()).andExpect(status().isNoContent());
		mailTo(session.email(), "Reset");

		requestReset(session.email()).andExpect(status().isNoContent());
		this.api.perform(post("/api/v1/users/me/email-verification"), session).andExpect(status().isNoContent());

		// One reset message and the one sent at registration; the repeats were dropped.
		verify(this.mailer, after(500).times(2)).send(eq(session.email()), anyString(), anyString());
	}

	@Test
	void theVerificationLinkCanBeSentAgainLater() throws Exception {
		Session session = this.api.newUser();
		String first = tokenFrom(mailTo(session.email(), "Confirm"), "/verify-email?token=");
		this.jdbcTemplate.update("UPDATE email_tokens SET created_at = now() - interval '2 minutes' WHERE user_id = ?::uuid",
				session.userId());

		this.api.perform(post("/api/v1/users/me/email-verification"), session).andExpect(status().isNoContent());

		ArgumentCaptor<String> bodies = ArgumentCaptor.forClass(String.class);
		verify(this.mailer, timeout(WAIT_MILLIS).times(2)).send(eq(session.email()), contains("Confirm"),
				bodies.capture());
		String second = tokenFrom(bodies.getAllValues().get(1), "/verify-email?token=");
		// Only the newest link works.
		confirmEmail(first).andExpect(status().isBadRequest());
		confirmEmail(second).andExpect(status().isNoContent());
	}

	@Test
	void registrationSucceedsWhenTheMailServerFails() throws Exception {
		doThrow(new IllegalStateException("connection refused")).when(this.mailer)
			.send(anyString(), anyString(), anyString());

		Session session = this.api.newUser();

		verify(this.mailer, timeout(WAIT_MILLIS)).send(eq(session.email()), anyString(), anyString());
		this.api.perform(get("/api/v1/users/me"), session).andExpect(status().isOk());
	}

	@Test
	void sendingTheLinkAgainNeedsASignedInUser() throws Exception {
		this.mockMvc.perform(post("/api/v1/users/me/email-verification")).andExpect(status().isUnauthorized());
		verify(this.mailer, never()).send(anyString(), anyString(), anyString());
	}

	private ResultActions requestReset(String email) throws Exception {
		return this.api.postJson("/api/v1/auth/password-reset/request", """
				{"email": "%s"}""".formatted(email));
	}

	private ResultActions confirmReset(String token, String password) throws Exception {
		return this.api.postJson("/api/v1/auth/password-reset/confirm", """
				{"token": "%s", "password": "%s"}""".formatted(token, password));
	}

	private ResultActions confirmEmail(String token) throws Exception {
		return this.api.postJson("/api/v1/auth/email-verification/confirm", """
				{"token": "%s"}""".formatted(token));
	}

	/** Waits for the message to this address whose subject contains the word, and returns its text. */
	private String mailTo(String email, String subjectWord) {
		ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
		verify(this.mailer, timeout(WAIT_MILLIS)).send(eq(email), contains(subjectWord), body.capture());
		return body.getValue();
	}

	private static String tokenFrom(String body, String linkPrefix) {
		Matcher matcher = Pattern.compile(Pattern.quote(linkPrefix) + "([A-Za-z0-9_-]{43})(?![A-Za-z0-9_-])").matcher(body);
		assertThat(matcher.find()).as("a link starting with %s in:%n%s", linkPrefix, body).isTrue();
		return matcher.group(1);
	}

}
