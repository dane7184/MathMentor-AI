package com.mathmentor.ratelimit;

import java.io.IOException;
import java.time.Clock;
import java.util.List;

import com.mathmentor.common.ApiException;
import com.mathmentor.config.AppProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.PathContainer;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

/**
 * Limits how often the costly endpoints can be called.
 * <ul>
 * <li><b>Sign-in endpoints</b>, per client address: slows password guessing, mass
 * registration and guessing of e-mailed links, and each call costs a password hash or
 * an e-mail.</li>
 * <li><b>Endpoints that call the language model</b>, per user: each call costs money.</li>
 * <li><b>Endpoints that call the math engine</b>, per user: the engine runs a few
 * computations at a time, and one user must not occupy it.</li>
 * </ul>
 * Reads are not limited. Runs after authentication, so the user is known.
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

	private static final PathPatternParser PARSER = PathPatternParser.defaultInstance;

	private static final List<PathPattern> AUTH = patterns("/api/v1/auth/login", "/api/v1/auth/register",
			"/api/v1/auth/refresh", "/api/v1/auth/password-reset/request", "/api/v1/auth/password-reset/confirm",
			"/api/v1/auth/email-verification/confirm", "/api/v1/users/me/email-verification",
			"/api/v1/users/me/deletion");

	private static final List<PathPattern> AI = patterns("/api/v1/problems/{problemId}/solutions/{solutionId}/explanation",
			"/api/v1/tutor/sessions/{sessionId}/messages", "/api/v1/images");

	private static final List<PathPattern> COMPUTE = patterns("/api/v1/problems/{problemId}/solutions",
			"/api/v1/practice/sets", "/api/v1/practice/sets/{setId}/questions/{questionId}/attempts",
			"/api/v1/graphs/plot");

	private final RateLimiter limiter;

	private final AppProperties.RateLimit settings;

	private final HandlerExceptionResolver resolver;

	public RateLimitFilter(AppProperties properties,
			@Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) {
		this.limiter = new RateLimiter(Clock.systemUTC());
		this.settings = properties.rateLimit();
		this.resolver = resolver;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return !this.settings.enabled() || !HttpMethod.POST.matches(request.getMethod());
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		PathContainer path = PathContainer.parsePath(request.getRequestURI().substring(request.getContextPath().length()));

		long retryAfter = 0;
		if (matches(AUTH, path)) {
			// The address is the proxy's unless forwarded headers are trusted; see deployment.md.
			retryAfter = this.limiter.tryAcquire("auth:" + request.getRemoteAddr(), this.settings.authPerMinute());
		}
		else {
			String userId = authenticatedUserId();
			if (userId != null && matches(AI, path)) {
				retryAfter = this.limiter.tryAcquire("ai:" + userId, this.settings.aiPerMinute());
			}
			else if (userId != null && matches(COMPUTE, path)) {
				retryAfter = this.limiter.tryAcquire("compute:" + userId, this.settings.computePerMinute());
			}
		}

		if (retryAfter > 0) {
			response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfter));
			this.resolver.resolveException(request, response, null, new ApiException(HttpStatus.TOO_MANY_REQUESTS,
					"RATE_LIMITED", "Too many requests. Try again in " + retryAfter + " seconds."));
			return;
		}
		chain.doFilter(request, response);
	}

	private static String authenticatedUserId() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		return (authentication instanceof JwtAuthenticationToken token) ? token.getToken().getSubject() : null;
	}

	private static boolean matches(List<PathPattern> patterns, PathContainer path) {
		return patterns.stream().anyMatch((pattern) -> pattern.matches(path));
	}

	private static List<PathPattern> patterns(String... patterns) {
		return List.of(patterns).stream().map(PARSER::parse).toList();
	}

}
