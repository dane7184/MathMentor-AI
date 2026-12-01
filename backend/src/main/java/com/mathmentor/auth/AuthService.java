package com.mathmentor.auth;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import com.mathmentor.common.ApiException;
import com.mathmentor.config.AppProperties;
import com.mathmentor.security.AccessToken;
import com.mathmentor.security.AccessTokenService;
import com.mathmentor.user.EmailAddress;
import com.mathmentor.user.User;
import com.mathmentor.user.UserRepository;
import com.mathmentor.user.UserResponse;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

	/** bcrypt reads at most 72 bytes of a password; longer input is rejected, not truncated. */
	private static final int MAX_PASSWORD_BYTES = 72;

	private final UserRepository users;

	private final PasswordEncoder passwordEncoder;

	private final AccessTokenService accessTokens;

	private final RefreshTokenService refreshTokens;

	private final AccountEmailService accountEmail;

	private final boolean mailEnabled;

	/** Compared against when the e-mail is unknown, so that case takes as long as a wrong password. */
	private final String dummyPasswordHash;

	public AuthService(UserRepository users, PasswordEncoder passwordEncoder, AccessTokenService accessTokens,
			RefreshTokenService refreshTokens, AccountEmailService accountEmail, AppProperties properties) {
		this.users = users;
		this.passwordEncoder = passwordEncoder;
		this.accessTokens = accessTokens;
		this.refreshTokens = refreshTokens;
		this.accountEmail = accountEmail;
		this.mailEnabled = properties.mail().enabled();
		this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
	}

	public AuthResponse register(RegisterRequest request) {
		requireUsablePassword(request.password());
		String email = EmailAddress.normalize(request.email());
		if (this.users.existsByEmail(email)) {
			throw emailTaken();
		}

		User user;
		try {
			user = this.users.saveAndFlush(
					new User(email, this.passwordEncoder.encode(request.password()), request.displayName().strip()));
		}
		catch (DataIntegrityViolationException ex) {
			// Two registrations for the same address raced; the unique index decided.
			throw emailTaken();
		}
		this.accountEmail.sendVerification(user);
		return issueTokens(user);
	}

	public AuthResponse login(LoginRequest request) {
		User user = this.users.findByEmail(EmailAddress.normalize(request.email())).orElse(null);
		String hash = (user != null) ? user.getPasswordHash() : this.dummyPasswordHash;
		boolean passwordMatches = !isTooLong(request.password())
				&& this.passwordEncoder.matches(request.password(), hash);

		if (user == null || !passwordMatches) {
			// One message for both cases: do not reveal which addresses have accounts.
			throw ApiException.unauthorized("INVALID_CREDENTIALS", "E-mail or password is incorrect.");
		}
		this.refreshTokens.deleteExpired(user.getId());
		return issueTokens(user);
	}

	public AuthResponse refresh(RefreshRequest request) {
		UUID userId = this.refreshTokens.consume(request.refreshToken());
		User user = this.users.findById(userId)
			.orElseThrow(() -> ApiException.unauthorized("INVALID_REFRESH_TOKEN",
					"The refresh token is invalid or has expired. Sign in again."));
		return issueTokens(user);
	}

	public void logout(RefreshRequest request) {
		this.refreshTokens.revoke(request.refreshToken());
	}

	private AuthResponse issueTokens(User user) {
		AccessToken accessToken = this.accessTokens.issue(user);
		String refreshToken = this.refreshTokens.issue(user.getId());
		return new AuthResponse(accessToken.value(), "Bearer", accessToken.expiresIn().toSeconds(), refreshToken,
				UserResponse.from(user, this.mailEnabled));
	}

	/** Rejects a new password that bcrypt would silently cut short. */
	static void requireUsablePassword(String password) {
		if (isTooLong(password)) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "PASSWORD_TOO_LONG",
					"Password is too long. Use at most 72 bytes; accented characters and emoji count as several.");
		}
	}

	private static boolean isTooLong(String password) {
		return password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES;
	}

	private static ApiException emailTaken() {
		return new ApiException(HttpStatus.CONFLICT, "EMAIL_TAKEN", "An account with this e-mail already exists.");
	}

}
