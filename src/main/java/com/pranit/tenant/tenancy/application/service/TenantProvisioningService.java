package com.pranit.tenant.tenancy.application.service;

import java.util.UUID;

/**
 * Asynchronous orchestrator responsible for provisioning a tenant's isolated PostgreSQL
 * schema, applying tenant-scoped Flyway migrations, and triggering admin creation.
 */
public interface TenantProvisioningService {

    /**
     * Creates {@code tenant_<companyCode>}, executes tenant Flyway migrations (including
     * {@code users}, {@code roles}, {@code permissions}, {@code user_roles}, {@code role_permissions}),
     * transitions the tenant to {@code APPROVED}, and publishes {@code TenantApprovedEvent}.
     *
     * @param tenantId tenant identifier in {@code PROVISIONING} state
     */
    void provisionTenant(UUID tenantId);
}
