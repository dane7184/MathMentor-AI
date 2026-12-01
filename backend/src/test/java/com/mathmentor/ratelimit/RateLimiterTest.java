package com.mathmentor.ratelimit;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimiterTest {

	/** A clock the test moves by hand. */
	private static final class TestClock extends Clock {

		private Instant now = Instant.parse("2026-01-01T00:00:00Z");

		void advance(Duration duration) {
			this.now = this.now.plus(duration);
		}

		@Override
		public Instant instant() {
			return this.now;
		}

		@Override
		public ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(ZoneId zone) {
			return this;
		}

	}

	private final TestClock clock = new TestClock();

	private final RateLimiter limiter = new RateLimiter(this.clock);

	@Test
	void allowsRequestsUpToTheLimitThenRefuses() {
		for (int request = 1; request <= 3; request++) {
			assertThat(this.limiter.tryAcquire("user", 3)).as("request %d", request).isZero();
		}

		assertThat(this.limiter.tryAcquire("user", 3)).isEqualTo(60);
	}

	@Test
	void saysHowLongUntilTheWindowEnds() {
		this.limiter.tryAcquire("user", 1);
		this.clock.advance(Duration.ofSeconds(45));

		assertThat(this.limiter.tryAcquire("user", 1)).isEqualTo(15);

		this.clock.advance(Duration.ofMillis(14_500));
		assertThat(this.limiter.tryAcquire("user", 1)).isEqualTo(1);
	}

	@Test
	void allowsRequestsAgainOnceTheWindowHasPassed() {
		this.limiter.tryAcquire("user", 1);
		assertThat(this.limiter.tryAcquire("user", 1)).isPositive();

		this.clock.advance(Duration.ofMinutes(1));

		assertThat(this.limiter.tryAcquire("user", 1)).isZero();
		assertThat(this.limiter.tryAcquire("user", 1)).isPositive();
	}

	@Test
	void countsEachKeySeparately() {
		assertThat(this.limiter.tryAcquire("auth:1.2.3.4", 1)).isZero();
		assertThat(this.limiter.tryAcquire("auth:1.2.3.4", 1)).isPositive();

		assertThat(this.limiter.tryAcquire("auth:5.6.7.8", 1)).isZero();
		assertThat(this.limiter.tryAcquire("ai:1.2.3.4", 1)).isZero();
	}

	@Test
	void refusedRequestsDoNotExtendTheWindow() {
		this.limiter.tryAcquire("user", 1);
		for (int i = 0; i < 50; i++) {
			this.clock.advance(Duration.ofSeconds(1));
			this.limiter.tryAcquire("user", 1);
		}
		this.clock.advance(Duration.ofSeconds(10));

		assertThat(this.limiter.tryAcquire("user", 1)).isZero();
	}

	@Test
	void keepsWorkingWhenManyKeysHaveBeenSeen() {
		for (int key = 0; key < 25_000; key++) {
			this.limiter.tryAcquire("auth:" + key, 1);
		}
		this.clock.advance(Duration.ofMinutes(2));

		assertThat(this.limiter.tryAcquire("auth:1", 1)).isZero();
		assertThat(this.limiter.tryAcquire("auth:1", 1)).isPositive();
	}

}
