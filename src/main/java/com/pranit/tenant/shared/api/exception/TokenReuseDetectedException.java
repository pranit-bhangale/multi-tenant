package com.pranit.tenant.shared.api.exception;

import java.util.Map;

/**
 * Thrown when a previously rotated/revoked refresh token is replayed, triggering
 * full token-family and Redis session revocation.
 */
public final class TokenReuseDetectedException extends DomainException {

    public TokenReuseDetectedException(final String message, final Map<String, Object> metadata) {
        super(ErrorCode.TOKEN_REUSE_DETECTED, message, metadata);
    }
}
