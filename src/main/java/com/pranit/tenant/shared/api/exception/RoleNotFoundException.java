package com.pranit.tenant.shared.api.exception;

/**
 * Thrown when one or more requested {@code Role} entries cannot be found in the active tenant schema.
 */
public final class RoleNotFoundException extends DomainException {

    public RoleNotFoundException(final String message) {
        super(ErrorCode.ROLE_NOT_FOUND, message);
    }
}
