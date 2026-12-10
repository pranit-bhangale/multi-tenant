package com.pranit.tenant.shared.api.exception;

/**
 * Thrown when a JWT access or refresh token has expired.
 */
public final class TokenExpiredDomainException extends DomainException {

    public TokenExpiredDomainException(final String message) {
        super(ErrorCode.TOKEN_EXPIRED, message);
    }
}
