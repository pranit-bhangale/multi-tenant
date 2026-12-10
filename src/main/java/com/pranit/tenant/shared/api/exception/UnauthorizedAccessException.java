package com.pranit.tenant.shared.api.exception;

/**
 * Thrown when authentication credentials or JWT tokens are missing, malformed, or revoked.
 */
public final class UnauthorizedAccessException extends DomainException {

    public UnauthorizedAccessException(final String message) {
        super(ErrorCode.UNAUTHORIZED_ACCESS, message);
    }
}
