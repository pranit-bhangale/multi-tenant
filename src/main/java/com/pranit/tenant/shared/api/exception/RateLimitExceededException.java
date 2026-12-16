package com.pranit.tenant.shared.api.exception;

import java.util.Map;

/**
 * Thrown when a client exceeds the configured rate limit on protected endpoints (HTTP 429).
 */
public final class RateLimitExceededException extends DomainException {

    public RateLimitExceededException(final String message) {
        super(ErrorCode.RATE_LIMIT_EXCEEDED, message);
    }

    public RateLimitExceededException(final String message, final Map<String, Object> metadata) {
        super(ErrorCode.RATE_LIMIT_EXCEEDED, message, metadata);
    }
}
