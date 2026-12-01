package com.mathmentor.ratelimit;

import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Counts requests per key in fixed one-minute windows.
 * <p>
 * The counts live in this process's memory. That is right for one backend instance; with
 * several, each would count separately and the effective limit would be multiplied, so a
 * shared store (Redis) is needed before scaling out.
 */
public class RateLimiter {

	private static final long WINDOW_MILLIS = Duration.ofMinutes(1).toMillis();

	/** Above this many tracked keys, finished windows are swept out. */
	private static final int SWEEP_THRESHOLD = 10_000;

	private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

	private final Clock clock;

	public RateLimiter(Clock clock) {
		this.clock = clock;
	}

	/**
	 * Records one request for a key.
	 * @param limit how many requests the key may make per minute
	 * @return 0 if the request is allowed, otherwise how many seconds until it would be
	 */
	public long tryAcquire(String key, int limit) {
		long now = this.clock.millis();
		if (this.windows.size() > SWEEP_THRESHOLD) {
			this.windows.values().removeIf((window) -> now - window.start >= WINDOW_MILLIS);
		}
		Window window = this.windows.compute(key, (ignored, current) -> {
			if (current == null || now - current.start >= WINDOW_MILLIS) {
				return new Window(now, 1);
			}
			return new Window(current.start, current.count + 1);
		});
		if (window.count <= limit) {
			return 0;
		}
		long remainingMillis = WINDOW_MILLIS - (now - window.start);
		return Math.max(1, (remainingMillis + 999) / 1000);
	}

	private record Window(long start, int count) {
	}

}
