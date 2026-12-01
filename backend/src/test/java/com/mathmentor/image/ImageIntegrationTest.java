package com.mathmentor.image;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
import com.mathmentor.ai.AiDeclinedException;
import com.mathmentor.ai.AiUnavailableException;
import com.mathmentor.ai.VisionModel;
import com.mathmentor.mathengine.MathEngineClient;
import com.mathmentor.mathengine.MathEngineInspection;
import com.mathmentor.mathengine.MathEngineRejectedException;
import com.mathmentor.mathengine.MathEngineUnavailableException;
import com.mathmentor.storage.ImageStorage;
import com.mathmentor.support.ApiIntegrationTest;
import com.mathmentor.support.ApiTestClient.Session;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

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
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The image API with the vision model and the math engine replaced by mocks, and real
 * (filesystem) image storage.
 */
class ImageIntegrationTest extends ApiIntegrationTest {

	private static final byte[] PNG = ImageFormatTest.PNG;

	@MockitoBean
	VisionModel visionModel;

	@MockitoBean
	MathEngineClient mathEngine;

	@Autowired
	ImageStorage storage;

	@Autowired
	JdbcTemplate jdbcTemplate;

	// ------------------------------------------------------------- helpers

	private ResultActions upload(Session session, byte[] content, String declaredType) throws Exception {
		return this.mockMvc.perform(multipart("/api/v1/images")
			.file(new MockMultipartFile("file", "photo.bin", declaredType, content))
			.header(HttpHeaders.AUTHORIZATION, session.bearer()));
	}

	private void modelReads(boolean containsMath, String latex, String note) {
		given(this.visionModel.describeImage(anyString(), any(), anyString(), eq(RecognizedProblem.class)))
			.willReturn(new RecognizedProblem(containsMath, latex, note));
	}

	private void engineReads(String latex) {
		given(this.mathEngine.inspect(latex))
			.willReturn(new MathEngineInspection("2 x + 5 = 15", "equation", List.of("x"), List.of("solve")));
	}

	private String uploadedImageId(Session session) throws Exception {
		modelReads(true, "2x+5=15", "");
		engineReads("2x+5=15");
		String body = upload(session, PNG, "image/png").andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return JsonPath.read(body, "$.data.id");
	}

	private String storageKey(String imageId) {
		return this.jdbcTemplate.queryForObject("SELECT storage_key FROM problem_images WHERE id = ?::uuid",
				String.class, imageId);
	}

	private int imagesOf(Session session) {
		return this.jdbcTemplate.queryForObject("SELECT count(*) FROM problem_images WHERE user_id = ?::uuid",
				Integer.class, session.userId());
	}

	// ------------------------------------------------------------- upload

	@Test
	void uploadReadsTheImageChecksItWithTheEngineAndKeepsIt() throws Exception {
		Session session = this.api.newUser();
		modelReads(true, "  2x+5=15 ", "  The 5 could be an S. ");
		engineReads("2x+5=15");

		String body = upload(session, PNG, "image/png").andExpect(status().isCreated())
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(jsonPath("$.data.contentType").value("image/png"))
			.andExpect(jsonPath("$.data.sizeBytes").value(PNG.length))
			.andExpect(jsonPath("$.data.recognition.containsMath").value(true))
			.andExpect(jsonPath("$.data.recognition.latex").value("2x+5=15"))
			.andExpect(jsonPath("$.data.recognition.note").value("The 5 could be an S."))
			.andExpect(jsonPath("$.data.engineCheck.status").value("READABLE"))
			.andExpect(jsonPath("$.data.engineCheck.inputLatex").value("2 x + 5 = 15"))
			.andExpect(jsonPath("$.data.engineCheck.kind").value("equation"))
			.andExpect(jsonPath("$.data.engineCheck.variables[0]").value("x"))
			// In the spelling the solutions API accepts.
			.andExpect(jsonPath("$.data.engineCheck.operations[0]").value("SOLVE"))
			.andReturn()
			.getResponse()
			.getContentAsString();
		String imageId = JsonPath.read(body, "$.data.id");

		// The bytes are in storage under a key the server chose, inside the user's folder.
		String key = storageKey(imageId);
		assertThat(key).startsWith(session.userId() + "/").endsWith(".png").doesNotContain("photo");
		assertThat(this.storage.get(key)).contains(PNG);

		ArgumentCaptor<byte[]> sentImage = ArgumentCaptor.forClass(byte[].class);
		ArgumentCaptor<String> instructions = ArgumentCaptor.forClass(String.class);
		verify(this.visionModel).describeImage(instructions.capture(), sentImage.capture(), eq("image/png"),
				eq(RecognizedProblem.class));
		assertThat(sentImage.getValue()).isEqualTo(PNG);
		assertThat(instructions.getValue()).contains("Do not solve it").contains("\\frac{a}{b}");
	}

	@Test
	void theFormatComesFromTheFileNotFromWhatTheClientClaims() throws Exception {
		Session session = this.api.newUser();
		modelReads(true, "x", "");
		engineReads("x");

		// A JPEG declared as a PNG is treated as the JPEG it is.
		upload(session, ImageFormatTest.JPEG, "image/png").andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.contentType").value("image/jpeg"));
		verify(this.visionModel).describeImage(anyString(), any(), eq("image/jpeg"), eq(RecognizedProblem.class));

		// A page of script declared as a PNG is not an image at all.
		upload(session, "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8), "image/png")
			.andExpect(status().isUnsupportedMediaType())
			.andExpect(jsonPath("$.error.code").value("UNSUPPORTED_IMAGE_TYPE"));
		upload(session, "<svg xmlns='http://www.w3.org/2000/svg'/>".getBytes(StandardCharsets.UTF_8), "image/svg+xml")
			.andExpect(status().isUnsupportedMediaType());

		assertThat(imagesOf(session)).isEqualTo(1);
	}

	@Test
	void anImageWithoutMathematicsIsKeptButHasNothingToCheck() throws Exception {
		Session session = this.api.newUser();
		modelReads(false, "this should be ignored", "The photo shows a cat.");

		upload(session, PNG, "image/png").andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.recognition.containsMath").value(false))
			.andExpect(jsonPath("$.data.recognition.latex").doesNotExist())
			.andExpect(jsonPath("$.data.recognition.note").value("The photo shows a cat."))
			.andExpect(jsonPath("$.data.engineCheck").doesNotExist());

		verify(this.mathEngine, never()).inspect(any());
	}

	@Test
	void aTranscriptionTheEngineCannotReadIsReturnedWithTheReason() throws Exception {
		Session session = this.api.newUser();
		modelReads(true, "x+", "");
		given(this.mathEngine.inspect("x+"))
			.willThrow(new MathEngineRejectedException("INCOMPLETE_INPUT", "The problem looks unfinished."));

		upload(session, PNG, "image/png").andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.recognition.latex").value("x+"))
			.andExpect(jsonPath("$.data.engineCheck.status").value("UNREADABLE"))
			.andExpect(jsonPath("$.data.engineCheck.errorCode").value("INCOMPLETE_INPUT"))
			.andExpect(jsonPath("$.data.engineCheck.errorMessage").value("The problem looks unfinished."))
			.andExpect(jsonPath("$.data.engineCheck.operations.length()").value(0));
	}

	@Test
	void anUnreachableEngineDoesNotFailTheUpload() throws Exception {
		Session session = this.api.newUser();
		modelReads(true, "2x+5=15", "");
		given(this.mathEngine.inspect(any())).willThrow(new MathEngineUnavailableException("down", null));

		upload(session, PNG, "image/png").andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.recognition.latex").value("2x+5=15"))
			.andExpect(jsonPath("$.data.engineCheck.status").value("UNAVAILABLE"));
	}

	@Test
	void nothingIsKeptWhenTheImageCannotBeRead() throws Exception {
		Session session = this.api.newUser();

		given(this.visionModel.describeImage(anyString(), any(), anyString(), eq(RecognizedProblem.class)))
			.willThrow(new AiUnavailableException("HTTP 529", null));
		upload(session, PNG, "image/png").andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.error.code").value("AI_UNAVAILABLE"));

		willThrow(new AiDeclinedException("refusal")).given(this.visionModel)
			.describeImage(anyString(), any(), anyString(), eq(RecognizedProblem.class));
		upload(session, PNG, "image/png").andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.error.code").value("AI_DECLINED"));

		assertThat(imagesOf(session)).isZero();
	}

	@Test
	void uploadRejectsEmptyOversizedAndMissingFilesBeforeCallingTheModel() throws Exception {
		Session session = this.api.newUser();

		upload(session, new byte[0], "image/png").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("EMPTY_FILE"));

		byte[] tooLarge = Arrays.copyOf(PNG, ImageService.MAX_IMAGE_BYTES + 1);
		upload(session, tooLarge, "image/png").andExpect(status().isContentTooLarge())
			.andExpect(jsonPath("$.error.code").value("FILE_TOO_LARGE"));

		// The part must be called "file".
		this.mockMvc
			.perform(multipart("/api/v1/images").file(new MockMultipartFile("picture", "a.png", "image/png", PNG))
				.header(HttpHeaders.AUTHORIZATION, session.bearer()))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.success").value(false));
		// And the request must be multipart.
		this.api.perform(post("/api/v1/images").contentType(MediaType.APPLICATION_JSON).content("{}"), session)
			.andExpect(status().isUnsupportedMediaType());

		verify(this.visionModel, never()).describeImage(any(), any(), any(), any());
		assertThat(imagesOf(session)).isZero();
	}

	@Test
	void overlongModelOutputIsTruncated() throws Exception {
		Session session = this.api.newUser();
		modelReads(true, "x".repeat(10_000), "n".repeat(10_000));
		given(this.mathEngine.inspect(any())).willThrow(new MathEngineRejectedException("UNSUPPORTED_INPUT", "Too long."));

		String body = upload(session, PNG, "image/png").andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();

		assertThat(JsonPath.<String>read(body, "$.data.recognition.latex")).hasSize(4000);
		assertThat(JsonPath.<String>read(body, "$.data.recognition.note")).hasSize(300);
	}

	// ------------------------------------------------------------- reading back

	@Test
	void anImageCanBeReadBackWithItsContent() throws Exception {
		Session session = this.api.newUser();
		String imageId = uploadedImageId(session);

		this.api.perform(get("/api/v1/images/" + imageId), session)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.id").value(imageId))
			.andExpect(jsonPath("$.data.recognition.latex").value("2x+5=15"))
			.andExpect(jsonPath("$.data.engineCheck.status").value("READABLE"));

		this.api.perform(get("/api/v1/images/" + imageId + "/content"), session)
			.andExpect(status().isOk())
			.andExpect(content().contentType("image/png"))
			.andExpect(content().bytes(PNG))
			.andExpect(header().string("X-Content-Type-Options", "nosniff"))
			.andExpect(header().string("Content-Security-Policy", "default-src 'none'; sandbox"))
			.andExpect(header().string(HttpHeaders.CACHE_CONTROL, "max-age=3600, private"));
	}

	@Test
	void imagesArePrivateToTheirOwner() throws Exception {
		Session owner = this.api.newUser();
		Session other = this.api.newUser();
		String imageId = uploadedImageId(owner);

		this.api.perform(get("/api/v1/images/" + imageId), other)
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
		this.api.perform(get("/api/v1/images/" + imageId + "/content"), other).andExpect(status().isNotFound());
		this.api.perform(delete("/api/v1/images/" + imageId), other).andExpect(status().isNotFound());
		this.mockMvc.perform(get("/api/v1/images/" + imageId + "/content")).andExpect(status().isUnauthorized());
		this.mockMvc.perform(multipart("/api/v1/images").file(new MockMultipartFile("file", "a.png", "image/png", PNG)))
			.andExpect(status().isUnauthorized());

		this.api.perform(get("/api/v1/images/" + imageId + "/content"), owner).andExpect(status().isOk());
	}

	@Test
	void deletingAnImageRemovesItsRowAndItsStoredBytes() throws Exception {
		Session session = this.api.newUser();
		String imageId = uploadedImageId(session);
		String key = storageKey(imageId);

		this.api.perform(delete("/api/v1/images/" + imageId), session).andExpect(status().isNoContent());

		this.api.perform(get("/api/v1/images/" + imageId), session).andExpect(status().isNotFound());
		assertThat(this.storage.get(key)).isEmpty();
	}

	@Test
	void anImageWhoseBytesAreMissingFromStorageIsReportedAsNotFound() throws Exception {
		Session session = this.api.newUser();
		String imageId = uploadedImageId(session);
		this.storage.delete(storageKey(imageId));

		this.api.perform(get("/api/v1/images/" + imageId + "/content"), session).andExpect(status().isNotFound());
		// The description is still there.
		this.api.perform(get("/api/v1/images/" + imageId), session).andExpect(status().isOk());
	}

	// ------------------------------------------------------------- problems from images

	@Test
	void aProblemCanBeCreatedFromAnImageWithTheLatexTheStudentConfirmed() throws Exception {
		Session session = this.api.newUser();
		String imageId = uploadedImageId(session);

		// The student corrected the transcription before saving.
		String body = this.api
			.perform(post("/api/v1/problems").contentType(MediaType.APPLICATION_JSON).content("""
					{"inputLatex": "2x+6=15", "imageId": "%s"}""".formatted(imageId)), session)
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.source").value("IMAGE"))
			.andExpect(jsonPath("$.data.imageId").value(imageId))
			.andExpect(jsonPath("$.data.inputLatex").value("2x+6=15"))
			.andReturn()
			.getResponse()
			.getContentAsString();
		String problemId = JsonPath.read(body, "$.data.id");

		// A typed problem has no image.
		this.api
			.perform(post("/api/v1/problems").contentType(MediaType.APPLICATION_JSON).content("""
					{"inputLatex": "x=1"}"""), session)
			.andExpect(jsonPath("$.data.source").value("TYPED"))
			.andExpect(jsonPath("$.data.imageId").doesNotExist());

		// Deleting the image keeps the problem.
		this.api.perform(delete("/api/v1/images/" + imageId), session).andExpect(status().isNoContent());
		this.api.perform(get("/api/v1/problems/" + problemId), session)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.source").value("IMAGE"))
			.andExpect(jsonPath("$.data.imageId").doesNotExist());
	}

	@Test
	void aProblemCannotUseAnotherUsersImageOrOneThatDoesNotExist() throws Exception {
		Session owner = this.api.newUser();
		Session other = this.api.newUser();
		String imageId = uploadedImageId(owner);

		this.api
			.perform(post("/api/v1/problems").contentType(MediaType.APPLICATION_JSON).content("""
					{"inputLatex": "x=1", "imageId": "%s"}""".formatted(imageId)), other)
			.andExpect(status().isNotFound());
		this.api
			.perform(post("/api/v1/problems").contentType(MediaType.APPLICATION_JSON).content("""
					{"inputLatex": "x=1", "imageId": "%s"}""".formatted(UUID.randomUUID())), owner)
			.andExpect(status().isNotFound());
	}

}
