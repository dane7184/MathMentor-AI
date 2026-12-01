package com.mathmentor.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import com.mathmentor.auth.EmailToken.Purpose;
import com.mathmentor.common.ApiException;
import com.mathmentor.config.AppProperties;
import com.mathmentor.mail.Mailer;
import com.mathmentor.user.EmailAddress;
import com.mathmentor.user.User;
import com.mathmentor.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Password reset and address verification: both send a link holding a single-use token,
 * and act when the token comes back.
 * <p>
 * Messages are sent on another thread, after the token is committed. A request therefore
 * takes the same time whether or not the address has an account, and a slow mail server
 * does not hold it up. The price is that a failed delivery is only logged.
 */
@Service
public class AccountEmailService {

	private static final Logger log = LoggerFactory.getLogger(AccountEmailService.class);

	private static final Duration RESET_LINK_LIFETIME = Duration.ofHours(1);

	private static final Duration VERIFICATION_LINK_LIFETIME = Duration.ofDays(7);

	/** At most one message of a kind per account in this time, so nobody's inbox can be flooded. */
	private static final Duration MINIMUM_INTERVAL = Duration.ofSeconds(60);

	private final UserRepository users;

	private final EmailTokenRepository tokens;

	private final RefreshTokenService refreshTokens;

	private final PasswordEncoder passwordEncoder;

	private final Mailer mailer;

	private final AppProperties.Mail settings;

	private final TaskExecutor executor;

	private final TransactionTemplate transaction;

	public AccountEmailService(UserRepository users, EmailTokenRepository tokens, RefreshTokenService refreshTokens,
			PasswordEncoder passwordEncoder, Mailer mailer, AppProperties properties,
			@Qualifier("applicationTaskExecutor") TaskExecutor executor, TransactionTemplate transaction) {
		this.users = users;
		this.tokens = tokens;
		this.refreshTokens = refreshTokens;
		this.passwordEncoder = passwordEncoder;
		this.mailer = mailer;
		this.settings = properties.mail();
		this.executor = executor;
		this.transaction = transaction;
	}

	/** Sends a new account the link that confirms its address. Does nothing without a mail server. */
	public void sendVerification(User user) {
		if (this.settings.enabled() && !user.isEmailVerified()) {
			issueAndSend(user, Purpose.EMAIL_VERIFICATION);
		}
	}

	public void resendVerification(UUID userId) {
		requireMail();
		User user = this.users.findById(userId)
			.orElseThrow(() -> ApiException.unauthorized("UNAUTHORIZED", "This account no longer exists."));
		sendVerification(user);
	}

	/** Sends a reset link if the address has an account; otherwise does nothing, silently. */
	public void requestPasswordReset(String email) {
		requireMail();
		this.users.findByEmail(EmailAddress.normalize(email))
			.ifPresent((user) -> issueAndSend(user, Purpose.PASSWORD_RESET));
	}

	/** Sets a new password and ends every session of the account. */
	public void resetPassword(String token, String password) {
		AuthService.requireUsablePassword(password);
		String passwordHash = this.passwordEncoder.encode(password);
		this.transaction.executeWithoutResult((status) -> {
			User user = consume(token, Purpose.PASSWORD_RESET);
			user.setPasswordHash(passwordHash);
			// The link arrived at the address, which proves the address as well.
			user.markEmailVerified(Instant.now());
			this.refreshTokens.revokeAll(user.getId());
		});
	}

	public void verifyEmail(String token) {
		this.transaction
			.executeWithoutResult((status) -> consume(token, Purpose.EMAIL_VERIFICATION).markEmailVerified(Instant.now()));
	}

	/** Uses up a token and returns its user. Call inside a transaction. */
	private User consume(String value, Purpose purpose) {
		Instant now = Instant.now();
		EmailToken token = this.tokens.findByTokenHash(OpaqueTokens.hash(value))
			.filter((found) -> found.getPurpose() == purpose && !found.isExpired(now))
			.orElseThrow(AccountEmailService::invalidLink);
		if (token.isUsed() || this.tokens.markUsed(token.getId(), now) == 0) {
			throw invalidLink();
		}
		return this.users.findById(token.getUserId()).orElseThrow(AccountEmailService::invalidLink);
	}

	private void issueAndSend(User user, Purpose purpose) {
		Duration lifetime = (purpose == Purpose.PASSWORD_RESET) ? RESET_LINK_LIFETIME : VERIFICATION_LINK_LIFETIME;
		String value = this.transaction.execute((status) -> {
			Instant now = Instant.now();
			if (this.tokens.existsByUserIdAndPurposeAndCreatedAtAfter(user.getId(), purpose,
					now.minus(MINIMUM_INTERVAL))) {
				return null;
			}
			// Only the newest link works.
			this.tokens.deleteForUser(user.getId(), purpose);
			String token = OpaqueTokens.generate();
			this.tokens.save(new EmailToken(user.getId(), purpose, OpaqueTokens.hash(token), now.plus(lifetime)));
			return token;
		});
		if (value == null) {
			return;
		}

		String to = user.getEmail();
		String subject = subject(purpose);
		String body = body(purpose, user.getDisplayName(), value);
		this.executor.execute(() -> {
			try {
				this.mailer.send(to, subject, body);
			}
			catch (RuntimeException ex) {
				// The address is personal data; the user id is enough to find the account.
				log.warn("Could not send a {} message to user {}: {}", purpose, user.getId(), ex.toString());
			}
		});
	}

	private static String subject(Purpose purpose) {
		return switch (purpose) {
			case PASSWORD_RESET -> "Reset your MathMentor AI password";
			case EMAIL_VERIFICATION -> "Confirm your e-mail address for MathMentor AI";
		};
	}

	private String body(Purpose purpose, String name, String token) {
		return switch (purpose) {
			case PASSWORD_RESET -> """
					Hello %s,

					Someone asked to reset the password of your MathMentor AI account. To choose a new \
					password, open this link within one hour:

					%s

					If it was not you, ignore this message: your password stays as it is.
					""".formatted(name, this.settings.link("/reset-password?token=" + token));
			case EMAIL_VERIFICATION -> """
					Hello %s,

					Welcome to MathMentor AI. To confirm that this is your e-mail address, open this link \
					within seven days:

					%s

					If you did not create an account, ignore this message.
					""".formatted(name, this.settings.link("/verify-email?token=" + token));
		};
	}

	private void requireMail() {
		if (!this.settings.enabled()) {
			throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "EMAIL_NOT_CONFIGURED",
					"This server cannot send e-mail.");
		}
	}

	private static ApiException invalidLink() {
		return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_LINK",
				"This link is invalid, has expired or was already used. Request a new one.");
	}

}
