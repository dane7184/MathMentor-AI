package com.mathmentor.auth;

import com.mathmentor.user.UserResponse;

/**
 * @param accessToken JWT to send as {@code Authorization: Bearer <token>}
 * @param tokenType always {@code Bearer}
 * @param expiresIn seconds until the access token expires
 * @param refreshToken single-use token that buys a new pair from {@code /auth/refresh}
 * @param user the signed-in account
 */
public record AuthResponse(String accessToken, String tokenType, long expiresIn, String refreshToken,
		UserResponse user) {
}
