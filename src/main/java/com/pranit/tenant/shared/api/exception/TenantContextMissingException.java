package com.pranit.tenant.shared.api.exception;

/**
 * Thrown when a tenant-scoped operation is invoked without an active tenant or schema context.
 */
public final class TenantContextMissingException extends DomainException {

    public TenantContextMissingException(final String message) {
        super(ErrorCode.TENANT_CONTEXT_MISSING, message);
    }
}
