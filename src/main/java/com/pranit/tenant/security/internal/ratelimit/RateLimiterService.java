package com.pranit.tenant.security.internal.ratelimit;

import java.time.Duration;

/**
 * Strategy interface for distributed endpoint rate limiting.
 */
public interface RateLimiterService {

    /**
     * Attempts to consume one permit from {@code key} within the given fixed window.
     *
     * @param key     unique rate-limit bucket key
     * @param limit   maximum allowed requests per window
     * @param window  window duration
     * @return decision containing allowance, remaining permits, and retry-after seconds
     */
    RateLimitDecision tryConsume(String key, int limit, Duration window);

    record RateLimitDecision(
            boolean allowed,
            int limit,
            int remaining,
            long retryAfterSeconds
    ) {
    }
}
