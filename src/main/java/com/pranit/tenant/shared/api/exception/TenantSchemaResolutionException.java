package com.pranit.tenant.shared.api.exception;

import java.util.Map;

/**
 * Thrown when a tenant identifier or company code cannot be resolved to a valid PostgreSQL schema.
 */
public final class TenantSchemaResolutionException extends DomainException {

    public TenantSchemaResolutionException(final String message) {
        super(ErrorCode.TENANT_SCHEMA_RESOLUTION_FAILED, message);
    }

    public TenantSchemaResolutionException(final String message, final Throwable cause) {
        super(ErrorCode.TENANT_SCHEMA_RESOLUTION_FAILED, message, Map.of(), cause);
    }
}
