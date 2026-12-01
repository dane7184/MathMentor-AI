package com.mathmentor.user;

import com.mathmentor.auth.AccountEmailService;
import com.mathmentor.common.ApiResponse;
import com.mathmentor.config.AppProperties;
import com.mathmentor.security.CurrentUser;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

	private final UserService userService;

	private final AccountEmailService accountEmail;

	private final AccountDeletionService accountDeletion;

	private final boolean mailEnabled;

	public UserController(UserService userService, AccountEmailService accountEmail,
			AccountDeletionService accountDeletion, AppProperties properties) {
		this.userService = userService;
		this.accountEmail = accountEmail;
		this.accountDeletion = accountDeletion;
		this.mailEnabled = properties.mail().enabled();
	}

	@GetMapping("/me")
	public ApiResponse<UserResponse> me(@AuthenticationPrincipal Jwt jwt) {
		return ApiResponse.ok(UserResponse.from(this.userService.getAuthenticated(CurrentUser.id(jwt)), this.mailEnabled));
	}

	@PatchMapping("/me")
	public ApiResponse<UserResponse> updateMe(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody UpdateProfileRequest request) {
		return ApiResponse
			.ok(UserResponse.from(this.userService.updateProfile(CurrentUser.id(jwt), request), this.mailEnabled));
	}

	/** Sends the link that confirms the caller's address again. */
	@PostMapping("/me/email-verification")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void resendEmailVerification(@AuthenticationPrincipal Jwt jwt) {
		this.accountEmail.resendVerification(CurrentUser.id(jwt));
	}

	/**
	 * Deletes the caller's account and everything in it. A POST with the password in the
	 * body rather than a DELETE, whose body proxies may drop.
	 */
	@PostMapping("/me/deletion")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deleteMe(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody DeleteAccountRequest request) {
		this.accountDeletion.delete(CurrentUser.id(jwt), request.password());
	}

}
