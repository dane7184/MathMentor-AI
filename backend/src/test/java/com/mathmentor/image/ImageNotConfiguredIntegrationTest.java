package com.mathmentor.image;

import com.mathmentor.support.ApiIntegrationTest;
import com.mathmentor.support.ApiTestClient.Session;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The default configuration has no vision model: uploads are refused and nothing is kept. */
class ImageNotConfiguredIntegrationTest extends ApiIntegrationTest {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void uploadingReportsThatPhotoReadingIsNotSetUp() throws Exception {
		Session session = this.api.newUser();

		this.mockMvc
			.perform(multipart("/api/v1/images")
				.file(new MockMultipartFile("file", "a.png", "image/png", ImageFormatTest.PNG))
				.header(HttpHeaders.AUTHORIZATION, session.bearer()))
			.andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.error.code").value("AI_NOT_CONFIGURED"))
			.andExpect(
					jsonPath("$.error.message").value("Reading problems from photos is not set up on this server."));

		assertThat(this.jdbcTemplate.queryForObject("SELECT count(*) FROM problem_images WHERE user_id = ?::uuid",
				Integer.class, session.userId()))
			.isZero();
	}

}
