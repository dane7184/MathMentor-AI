package com.mathmentor.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

import com.mathmentor.common.ApiException;
import com.mathmentor.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Issues and rotates refresh tokens. A token is 256 random bits handed to the client once;
 * the database keeps only its hash, so a leaked database cannot be used to sign in.
 */
@Service
public class RefreshTokenService {

	private static final Logger log = LoggerFactory.getLogger(RefreshTokenService.class);

	private static final int TOKEN_BYTES = 32;

	private final RefreshTokenRepository tokens;

	private final Duration timeToLive;

	private final SecureRandom random = new SecureRandom();

	public RefreshTokenService(RefreshTokenRepository tokens, AppProperties properties) {
		this.tokens = tokens;
		this.timeToLive = properties.security().refreshTokenTtl();
	}

	/** Creates a token for the user and returns its value, which cannot be recovered later. */
	@Transactional
	public String issue(UUID userId) {
		byte[] bytes = new byte[TOKEN_BYTES];
		this.random.nextBytes(bytes);
		String value = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
		this.tokens.save(new RefreshToken(userId, hash(value), Instant.now().plus(this.timeToLive)));
		return value;
	}

	/**
	 * Uses up a refresh token and returns the id of the user it belongs to. Each token
	 * works once. Presenting one that was already used means it was copied, so every
	 * session of that user is ended.
	 * <p>
	 * The transaction commits even when this throws, so that revocation is kept.
	 */
	@Transactional(noRollbackFor = ApiException.class)
	public UUID consume(String value) {
		Instant now = Instant.now();
		RefreshToken token = this.tokens.findByTokenHash(hash(value)).orElseThrow(RefreshTokenService::invalid);

		if (token.isExpired(now)) {
			throw invalid();
		}
		if (token.isRevoked() || this.tokens.revoke(token.getId(), now) == 0) {
			int revoked = this.tokens.revokeAllForUser(token.getUserId(), now);
			log.warn("Refresh token reuse detected for user {}; revoked {} active token(s)", token.getUserId(),
					revoked);
			throw invalid();
		}
		return token.getUserId();
	}

	/** Revokes a token. Unknown or already revoked tokens are ignored. */
	@Transactional
	public void revoke(String value) {
		this.tokens.findByTokenHash(hash(value)).ifPresent((token) -> this.tokens.revoke(token.getId(), Instant.now()));
	}

	@Transactional
	public void deleteExpired(UUID userId) {
		this.tokens.deleteExpiredForUser(userId, Instant.now());
	}

	private static ApiException invalid() {
		return ApiException.unauthorized("INVALID_REFRESH_TOKEN",
				"The refresh token is invalid or has expired. Sign in again.");
	}

	private static String hash(String value) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException("SHA-256 is required by the Java platform", ex);
		}
	}

}
