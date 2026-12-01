package com.mathmentor.security;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import com.mathmentor.config.AppProperties;
import com.mathmentor.user.User;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/** Issues the short-lived JWTs that authenticate API requests. */
@Service
public class AccessTokenService {

	public static final String ISSUER = "mathmentor";

	public static final String ROLE_CLAIM = "role";

	private final JwtEncoder encoder;

	private final Duration timeToLive;

	public AccessTokenService(JwtEncoder encoder, AppProperties properties) {
		this.encoder = encoder;
		this.timeToLive = properties.security().accessTokenTtl();
	}

	public AccessToken issue(User user) {
		Instant now = Instant.now();
		JwtClaimsSet claims = JwtClaimsSet.builder()
			.issuer(ISSUER)
			.subject(user.getId().toString())
			.id(UUID.randomUUID().toString())
			.issuedAt(now)
			.expiresAt(now.plus(this.timeToLive))
			.claim(ROLE_CLAIM, user.getRole().name())
			.build();
		JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
		String value = this.encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
		return new AccessToken(value, this.timeToLive);
	}

}
