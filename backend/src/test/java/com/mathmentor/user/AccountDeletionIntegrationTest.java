package com.mathmentor.user;

import java.util.List;

import com.jayway.jsonpath.JsonPath;
import com.mathmentor.ai.VisionModel;
import com.mathmentor.image.RecognizedProblem;
import com.mathmentor.mathengine.MathEngineClient;
import com.mathmentor.mathengine.MathEngineInspection;
import com.mathmentor.storage.ImageStorage;
import com.mathmentor.support.ApiIntegrationTest;
import com.mathmentor.support.ApiTestClient;
import com.mathmentor.support.ApiTestClient.Session;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Deleting an account, with real (filesystem) image storage. */
class AccountDeletionIntegrationTest extends ApiIntegrationTest {

	/** Enough of a PNG for the upload to be accepted: its signature and the start of a header. */
	private static final byte[] PNG = { (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 13 };

	/** Every table that holds a user's data directly. The rest hang off these. */
	private static final List<String> TABLES = List.of("refresh_tokens", "problems", "problem_images", "chat_sessions");

	@MockitoBean
	VisionModel visionModel;

	@MockitoBean
	MathEngineClient mathEngine;

	@Autowired
	ImageStorage storage;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void deletingAnAccountRemovesEverythingItOwnsIncludingImageFiles() throws Exception {
		Session session = this.api.newUser();
		String imageKey = fillWithData(session);
		assertThat(this.storage.get(imageKey)).isPresent();
		for (String table : TABLES) {
			assertThat(rows(table, session)).as(table).isPositive();
		}

		delete(session, ApiTestClient.PASSWORD).andExpect(status().isNoContent());

		assertThat(this.jdbcTemplate.queryForObject("SELECT count(*) FROM users WHERE id = ?::uuid", Integer.class,
				session.userId()))
			.isZero();
		for (String table : TABLES) {
			assertThat(rows(table, session)).as(table).isZero();
		}
		assertThat(this.storage.get(imageKey)).isEmpty();
	}

	@Test
	void aDeletedAccountCannotBeUsedAndItsAddressIsFreeAgain() throws Exception {
		Session session = this.api.newUser();
		delete(session, ApiTestClient.PASSWORD).andExpect(status().isNoContent());

		// The access token outlives the account by up to 15 minutes, but opens nothing.
		this.api.perform(get("/api/v1/users/me"), session).andExpect(status().isUnauthorized());
		this.api.refresh(session.refreshToken()).andExpect(status().isUnauthorized());
		this.api.login(session.email(), ApiTestClient.PASSWORD).andExpect(status().isUnauthorized());
		delete(session, ApiTestClient.PASSWORD).andExpect(status().isUnauthorized());

		this.api.register(session.email(), ApiTestClient.PASSWORD, "Second Time").andExpect(status().isCreated());
	}

	@Test
	void theWrongPasswordDeletesNothing() throws Exception {
		Session session = this.api.newUser();
		String imageKey = fillWithData(session);

		delete(session, "not the password").andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("WRONG_PASSWORD"));
		delete(session, "x".repeat(100)).andExpect(status().isForbidden());
		this.api.perform(post("/api/v1/users/me/deletion").contentType(MediaType.APPLICATION_JSON).content("{}"), session)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

		this.api.perform(get("/api/v1/users/me"), session).andExpect(status().isOk());
		assertThat(rows("problems", session)).isPositive();
		assertThat(this.storage.get(imageKey)).isPresent();
	}

	@Test
	void deletingOneAccountLeavesOthersAlone() throws Exception {
		Session leaving = this.api.newUser();
		Session staying = this.api.newUser();
		fillWithData(leaving);
		String stayingKey = fillWithData(staying);

		delete(leaving, ApiTestClient.PASSWORD).andExpect(status().isNoContent());

		this.api.perform(get("/api/v1/users/me"), staying).andExpect(status().isOk());
		for (String table : TABLES) {
			assertThat(rows(table, staying)).as(table).isPositive();
		}
		assertThat(this.storage.get(stayingKey)).isPresent();
	}

	@Test
	void deletingNeedsASignedInUser() throws Exception {
		this.api.postJson("/api/v1/users/me/deletion", """
				{"password": "%s"}""".formatted(ApiTestClient.PASSWORD)).andExpect(status().isUnauthorized());
	}

	private ResultActions delete(Session session, String password) throws Exception {
		return this.api
			.perform(post("/api/v1/users/me/deletion").contentType(MediaType.APPLICATION_JSON).content("""
					{"password": "%s"}""".formatted(password)), session);
	}

	/** Gives the user an uploaded image, a problem and a tutor session. Returns the image's storage key. */
	private String fillWithData(Session session) throws Exception {
		given(this.visionModel.describeImage(anyString(), any(), anyString(), eq(RecognizedProblem.class)))
			.willReturn(new RecognizedProblem(true, "2x+5=15", ""));
		given(this.mathEngine.inspect("2x+5=15"))
			.willReturn(new MathEngineInspection("2 x + 5 = 15", "equation", List.of("x"), List.of("solve")));
		String image = this.mockMvc
			.perform(multipart("/api/v1/images").file(new MockMultipartFile("file", "photo.png", "image/png", PNG))
				.header(HttpHeaders.AUTHORIZATION, session.bearer()))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		String imageId = JsonPath.read(image, "$.data.id");

		this.api.perform(post("/api/v1/problems").contentType(MediaType.APPLICATION_JSON).content("""
				{"inputLatex": "2x+5=15", "imageId": "%s"}""".formatted(imageId)), session)
			.andExpect(status().isCreated());
		this.api.perform(post("/api/v1/tutor/sessions").contentType(MediaType.APPLICATION_JSON).content("{}"), session)
			.andExpect(status().isCreated());

		return this.jdbcTemplate.queryForObject("SELECT storage_key FROM problem_images WHERE id = ?::uuid", String.class,
				imageId);
	}

	private int rows(String table, Session session) {
		return this.jdbcTemplate.queryForObject("SELECT count(*) FROM " + table + " WHERE user_id = ?::uuid",
				Integer.class, session.userId());
	}

}
