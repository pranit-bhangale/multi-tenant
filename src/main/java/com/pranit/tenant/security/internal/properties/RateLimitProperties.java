package com.pranit.tenant.security.internal.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Distributed Redis rate-limiting configuration for {@code /api/auth/**} endpoints.
 */
@ConfigurationProperties(prefix = "security.rate-limit")
public record RateLimitProperties(
        boolean enabled,
        int authMaxRequests,
        long windowSeconds,
        boolean trustProxyHeaders
) {
    public RateLimitProperties {
        if (authMaxRequests <= 0) {
            authMaxRequests = 20;
        }
        if (windowSeconds <= 0) {
            windowSeconds = 60L;
        }
    }
}
