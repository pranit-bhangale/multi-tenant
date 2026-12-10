package com.pranit.tenant.shared.api.exception;

import java.util.Map;

/**
 * Thrown when registering a tenant whose company code, schema, or contact email already exists.
 */
public final class DuplicateTenantException extends DomainException {

    public DuplicateTenantException(final String message) {
        super(ErrorCode.DUPLICATE_TENANT, message);
    }

    public DuplicateTenantException(final String message, final Map<String, Object> metadata) {
        super(ErrorCode.DUPLICATE_TENANT, message, metadata);
    }
}
