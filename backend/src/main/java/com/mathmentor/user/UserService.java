package com.mathmentor.user;

import java.util.UUID;

import com.mathmentor.common.ApiException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

	private final UserRepository users;

	public UserService(UserRepository users) {
		this.users = users;
	}

	/**
	 * Loads the account behind an access token. The token can outlive the account, in
	 * which case the caller is no longer authenticated.
	 */
	@Transactional(readOnly = true)
	public User getAuthenticated(UUID userId) {
		return this.users.findById(userId)
			.orElseThrow(() -> ApiException.unauthorized("UNAUTHORIZED", "This account no longer exists."));
	}

	@Transactional
	public User updateProfile(UUID userId, UpdateProfileRequest request) {
		User user = getAuthenticated(userId);
		user.setDisplayName(request.displayName().strip());
		return user;
	}

}
