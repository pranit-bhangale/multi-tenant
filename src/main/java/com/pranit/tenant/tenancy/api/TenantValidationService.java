package com.pranit.tenant.tenancy.api;

import java.util.UUID;

/**
 * Contract for verifying tenant existence and operational readiness across module boundaries.
 */
public interface TenantValidationService {

    /**
     * Checks whether the specified tenant exists, is not deleted, and is {@code ACTIVE}.
     *
     * @param tenantId tenant UUID
     * @return {@code true} if active
     */
    boolean isTenantActive(UUID tenantId);
}
