package com.pranit.tenant.shared.api.exception;

import java.util.Map;

/**
 * Thrown when an illegal lifecycle transition is attempted on a tenant (e.g., approving a non-PENDING tenant).
 */
public final class InvalidTenantStateException extends DomainException {

    public InvalidTenantStateException(final String message) {
        super(ErrorCode.INVALID_TENANT_STATE, message);
    }

    public InvalidTenantStateException(final String message, final Map<String, Object> metadata) {
        super(ErrorCode.INVALID_TENANT_STATE, message, metadata);
    }
}
