package com.pranit.tenant.shared.api.exception;

import java.util.Map;

/**
 * Thrown when creating or updating a user violates tenant-unique username or email constraints.
 */
public final class DuplicateUserException extends DomainException {

    public DuplicateUserException(final String message) {
        super(ErrorCode.DUPLICATE_USER, message);
    }

    public DuplicateUserException(final String message, final Map<String, Object> metadata) {
        super(ErrorCode.DUPLICATE_USER, message, metadata);
    }
}
