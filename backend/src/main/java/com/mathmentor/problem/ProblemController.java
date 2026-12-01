package com.mathmentor.problem;

import java.util.UUID;

import com.mathmentor.common.ApiResponse;
import com.mathmentor.common.PageResponse;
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
@RequestMapping("/api/v1/problems")
public class ProblemController {

	private final ProblemService problemService;

	public ProblemController(ProblemService problemService) {
		this.problemService = problemService;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<ProblemResponse> create(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody CreateProblemRequest request) {
		return ApiResponse.ok(ProblemResponse.from(this.problemService.create(CurrentUser.id(jwt), request)));
	}

	@GetMapping
	public ApiResponse<PageResponse<ProblemResponse>> list(@AuthenticationPrincipal Jwt jwt,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return ApiResponse
			.ok(PageResponse.from(this.problemService.list(CurrentUser.id(jwt), page, size), ProblemResponse::from));
	}

	@GetMapping("/{id}")
	public ApiResponse<ProblemResponse> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		return ApiResponse.ok(ProblemResponse.from(this.problemService.get(CurrentUser.id(jwt), id)));
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		this.problemService.delete(CurrentUser.id(jwt), id);
	}

}
