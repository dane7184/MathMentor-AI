package com.mathmentor.tutor;

import java.util.UUID;

import com.mathmentor.common.ApiResponse;
import com.mathmentor.common.PageResponse;
import com.mathmentor.security.CurrentUser;
import com.mathmentor.solution.SolutionResponse;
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

/** The tutor: explanations of engine solutions, and conversations. */
@RestController
@RequestMapping("/api/v1")
public class TutorController {

	private final ExplanationService explanationService;

	private final TutorChatService chatService;

	public TutorController(ExplanationService explanationService, TutorChatService chatService) {
		this.explanationService = explanationService;
		this.chatService = chatService;
	}

	@PostMapping("/problems/{problemId}/solutions/{solutionId}/explanation")
	public ApiResponse<SolutionResponse> explain(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID problemId,
			@PathVariable UUID solutionId) {
		return ApiResponse
			.ok(SolutionResponse.from(this.explanationService.explain(CurrentUser.id(jwt), problemId, solutionId)));
	}

	@PostMapping("/tutor/sessions")
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<ChatSessionResponse> createSession(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody CreateChatSessionRequest request) {
		return ApiResponse.ok(ChatSessionResponse.summary(this.chatService.create(CurrentUser.id(jwt), request)));
	}

	@GetMapping("/tutor/sessions")
	public ApiResponse<PageResponse<ChatSessionResponse>> listSessions(@AuthenticationPrincipal Jwt jwt,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return ApiResponse.ok(PageResponse.from(this.chatService.list(CurrentUser.id(jwt), page, size),
				ChatSessionResponse::summary));
	}

	@GetMapping("/tutor/sessions/{sessionId}")
	public ApiResponse<ChatSessionResponse> getSession(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID sessionId) {
		UUID userId = CurrentUser.id(jwt);
		return ApiResponse.ok(ChatSessionResponse.detail(this.chatService.get(userId, sessionId),
				this.chatService.messages(userId, sessionId)));
	}

	@DeleteMapping("/tutor/sessions/{sessionId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deleteSession(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID sessionId) {
		this.chatService.delete(CurrentUser.id(jwt), sessionId);
	}

	@PostMapping("/tutor/sessions/{sessionId}/messages")
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<ChatSessionResponse.Exchange> sendMessage(@AuthenticationPrincipal Jwt jwt,
			@PathVariable UUID sessionId, @Valid @RequestBody SendChatMessageRequest request) {
		return ApiResponse.ok(this.chatService.send(CurrentUser.id(jwt), sessionId, request));
	}

}
