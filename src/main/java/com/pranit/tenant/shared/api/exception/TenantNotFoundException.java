package com.pranit.tenant.shared.api.exception;

import java.util.Map;

/**
 * Thrown when a requested tenant does not exist in the {@code platform.tenants} registry.
 */
public final class TenantNotFoundException extends DomainException {

    public TenantNotFoundException(final String message) {
        super(ErrorCode.TENANT_NOT_FOUND, message);
    }

    public TenantNotFoundException(final String message, final Map<String, Object> metadata) {
        super(ErrorCode.TENANT_NOT_FOUND, message, metadata);
    }
}
