package com.mathmentor.practice;

import java.util.Arrays;
import java.util.UUID;

import com.mathmentor.common.ApiResponse;
import com.mathmentor.common.PageResponse;
import com.mathmentor.practice.PracticeResponses.AttemptResponse;
import com.mathmentor.practice.PracticeResponses.OptionsResponse;
import com.mathmentor.practice.PracticeResponses.ProgressResponse;
import com.mathmentor.practice.PracticeResponses.SetResponse;
import com.mathmentor.practice.PracticeResponses.TopicOption;
import com.mathmentor.security.CurrentUser;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/practice")
public class PracticeController {

	private final PracticeService practiceService;

	public PracticeController(PracticeService practiceService) {
		this.practiceService = practiceService;
	}

	/** What a practice set can be made of. */
	@GetMapping("/options")
	public ApiResponse<OptionsResponse> options() {
		return ApiResponse.ok(new OptionsResponse(
				Arrays.stream(PracticeTopic.values()).map((topic) -> new TopicOption(topic, topic.label())).toList(),
				Arrays.asList(Difficulty.values()), 10));
	}

	@PostMapping("/sets")
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<SetResponse> create(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody CreatePracticeSetRequest request) {
		return ApiResponse.ok(this.practiceService.create(CurrentUser.id(jwt), request));
	}

	@GetMapping("/sets")
	public ApiResponse<PageResponse<SetResponse>> list(@AuthenticationPrincipal Jwt jwt,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return ApiResponse.ok(this.practiceService.list(CurrentUser.id(jwt), page, size));
	}

	@GetMapping("/sets/{setId}")
	public ApiResponse<SetResponse> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID setId) {
		return ApiResponse.ok(this.practiceService.get(CurrentUser.id(jwt), setId));
	}

	@DeleteMapping("/sets/{setId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID setId) {
		this.practiceService.delete(CurrentUser.id(jwt), setId);
	}

	@PostMapping("/sets/{setId}/questions/{questionId}/attempts")
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<AttemptResponse> attempt(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID setId,
			@PathVariable UUID questionId, @Valid @RequestBody AttemptRequest request) {
		return ApiResponse.ok(this.practiceService.attempt(CurrentUser.id(jwt), setId, questionId, request));
	}

	@GetMapping("/progress")
	public ApiResponse<ProgressResponse> progress(@AuthenticationPrincipal Jwt jwt) {
		return ApiResponse.ok(this.practiceService.progress(CurrentUser.id(jwt)));
	}

}
