package com.pranit.tenant.tenancy.api;

import java.util.UUID;

/**
 * Contract for resolving a tenant identifier or company code into its PostgreSQL schema
 * and operational activation state.
 */
public interface TenantSchemaResolver {

    /**
     * Resolves a {@link UUID} tenant identifier to its PostgreSQL schema name.
     */
    String resolveTenantSchema(UUID tenantId);

    /**
     * Resolves a tenant UUID to full metadata including its lifecycle status and whether it is {@code ACTIVE}.
     */
    ResolvedTenant resolveByTenantId(UUID tenantId);

    /**
     * Resolves a unique company code to a {@link ResolvedTenant} containing tenant ID, schema,
     * lifecycle status, and {@code ACTIVE} readiness flag.
     */
    ResolvedTenant resolveByCompanyCode(String companyCode);

    /**
     * Immutable projection of a resolved tenant.
     *
     * @param tenantId    tenant UUID
     * @param companyCode normalized company code
     * @param schemaName  PostgreSQL schema name
     * @param status      current tenant status name ({@code PENDING}, {@code PROVISIONING},
     *                    {@code APPROVED}, {@code ACTIVE}, {@code SUSPENDED}, {@code INACTIVE})
     * @param active      {@code true} ONLY when status is {@code ACTIVE}
     */
    record ResolvedTenant(
            UUID tenantId,
            String companyCode,
            String schemaName,
            String status,
            boolean active
    ) {
    }
}
