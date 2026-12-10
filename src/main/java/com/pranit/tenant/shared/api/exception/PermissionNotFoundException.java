package com.pranit.tenant.shared.api.exception;

/**
 * Thrown when one or more requested {@code Permission} entries cannot be found in the active tenant schema.
 */
public final class PermissionNotFoundException extends DomainException {

    public PermissionNotFoundException(final String message) {
        super(ErrorCode.PERMISSION_NOT_FOUND, message);
    }
}
