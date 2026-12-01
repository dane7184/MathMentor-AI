package com.mathmentor.user;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import com.mathmentor.common.ApiException;
import com.mathmentor.image.ProblemImageRepository;
import com.mathmentor.storage.ImageStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Deletes an account and everything it owns. The database removes the rows (every table
 * hangs off the user with ON DELETE CASCADE); the files of uploaded images are outside
 * the database and are removed here.
 */
@Service
public class AccountDeletionService {

	private static final Logger log = LoggerFactory.getLogger(AccountDeletionService.class);

	/** bcrypt reads at most 72 bytes; no stored password is longer. */
	private static final int MAX_PASSWORD_BYTES = 72;

	private final UserRepository users;

	private final ProblemImageRepository images;

	private final ImageStorage storage;

	private final PasswordEncoder passwordEncoder;

	private final TransactionTemplate transaction;

	public AccountDeletionService(UserRepository users, ProblemImageRepository images, ImageStorage storage,
			PasswordEncoder passwordEncoder, TransactionTemplate transaction) {
		this.users = users;
		this.images = images;
		this.storage = storage;
		this.passwordEncoder = passwordEncoder;
		this.transaction = transaction;
	}

	/**
	 * @param password the account's password; deleting is refused without it, so a stolen
	 * session alone cannot destroy an account
	 */
	public void delete(UUID userId, String password) {
		User user = this.users.findById(userId)
			.orElseThrow(() -> ApiException.unauthorized("UNAUTHORIZED", "This account no longer exists."));
		boolean passwordMatches = password.getBytes(StandardCharsets.UTF_8).length <= MAX_PASSWORD_BYTES
				&& this.passwordEncoder.matches(password, user.getPasswordHash());
		if (!passwordMatches) {
			// Not 401: that would mean the session has ended, and it has not.
			throw new ApiException(HttpStatus.FORBIDDEN, "WRONG_PASSWORD", "The password is incorrect.");
		}

		List<String> imageKeys = this.transaction.execute((status) -> {
			List<String> keys = this.images.findStorageKeysByUserId(userId);
			this.users.deleteById(userId);
			return keys;
		});

		// After the rows are gone for good: a file without a row is waste, but a row
		// without its file would be a broken image if the deletion had been rolled back.
		int failed = 0;
		for (String key : imageKeys) {
			try {
				this.storage.delete(key);
			}
			catch (RuntimeException ex) {
				failed++;
				log.warn("Could not delete stored image {} of deleted user {}: {}", key, userId, ex.getMessage());
			}
		}
		log.info("Deleted user {} with {} image file(s), {} of which could not be removed", userId,
				imageKeys.size(), failed);
	}

}
