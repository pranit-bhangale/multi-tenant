package com.pranit.tenant.shared.api.exception;

import java.util.Map;

/**
 * Thrown when a requested user does not exist within the active tenant schema.
 */
public final class UserNotFoundException extends DomainException {

    public UserNotFoundException(final String message) {
        super(ErrorCode.USER_NOT_FOUND, message);
    }

    public UserNotFoundException(final String message, final Map<String, Object> metadata) {
        super(ErrorCode.USER_NOT_FOUND, message, metadata);
    }
}
