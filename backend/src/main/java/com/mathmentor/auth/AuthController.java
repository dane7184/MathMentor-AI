package com.mathmentor.auth;

import com.mathmentor.common.ApiResponse;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Public endpoints for creating an account, obtaining tokens and following e-mailed links. */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

	private final AuthService authService;

	private final AccountEmailService accountEmail;

	public AuthController(AuthService authService, AccountEmailService accountEmail) {
		this.authService = authService;
		this.accountEmail = accountEmail;
	}

	@PostMapping("/register")
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
		return ApiResponse.ok(this.authService.register(request));
	}

	@PostMapping("/login")
	public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
		return ApiResponse.ok(this.authService.login(request));
	}

	@PostMapping("/refresh")
	public ApiResponse<AuthResponse> refresh(@Valid @RequestBody RefreshRequest request) {
		return ApiResponse.ok(this.authService.refresh(request));
	}

	@PostMapping("/logout")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void logout(@Valid @RequestBody RefreshRequest request) {
		this.authService.logout(request);
	}

	/** Sends a reset link if the address has an account. The answer is the same either way. */
	@PostMapping("/password-reset/request")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void requestPasswordReset(@Valid @RequestBody PasswordResetRequest request) {
		this.accountEmail.requestPasswordReset(request.email());
	}

	@PostMapping("/password-reset/confirm")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void confirmPasswordReset(@Valid @RequestBody PasswordResetConfirmation request) {
		this.accountEmail.resetPassword(request.token(), request.password());
	}

	@PostMapping("/email-verification/confirm")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void confirmEmail(@Valid @RequestBody EmailVerificationConfirmation request) {
		this.accountEmail.verifyEmail(request.token());
	}

}
