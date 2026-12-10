package com.pranit.tenant.shared.api.exception;

import java.util.Map;

/**
 * Thrown when schema creation, Flyway migration, or rollback fails during tenant provisioning.
 */
public final class TenantProvisioningException extends DomainException {

    public TenantProvisioningException(final String message) {
        super(ErrorCode.TENANT_PROVISIONING_FAILED, message);
    }

    public TenantProvisioningException(
            final String message,
            final Map<String, Object> metadata,
            final Throwable cause
    ) {
        super(ErrorCode.TENANT_PROVISIONING_FAILED, message, metadata, cause);
    }
}
