package com.mathmentor.solution;

import java.util.List;
import java.util.UUID;

import com.mathmentor.common.ApiResponse;
import com.mathmentor.security.CurrentUser;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/problems/{problemId}/solutions")
public class SolutionController {

	private final SolutionService solutionService;

	public SolutionController(SolutionService solutionService) {
		this.solutionService = solutionService;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<SolutionResponse> create(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID problemId,
			@Valid @RequestBody CreateSolutionRequest request) {
		return ApiResponse
			.ok(SolutionResponse.from(this.solutionService.create(CurrentUser.id(jwt), problemId, request)));
	}

	@GetMapping
	public ApiResponse<List<SolutionResponse>> list(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID problemId) {
		return ApiResponse.ok(this.solutionService.list(CurrentUser.id(jwt), problemId)
			.stream()
			.map(SolutionResponse::from)
			.toList());
	}

	@GetMapping("/{solutionId}")
	public ApiResponse<SolutionResponse> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID problemId,
			@PathVariable UUID solutionId) {
		return ApiResponse
			.ok(SolutionResponse.from(this.solutionService.get(CurrentUser.id(jwt), problemId, solutionId)));
	}

}
