package com.pranit.tenant.tenancy.application.service;

import com.pranit.tenant.shared.api.dto.PageResponse;
import com.pranit.tenant.tenancy.application.dto.TenantRegisterRequest;
import com.pranit.tenant.tenancy.application.dto.TenantResponse;
import com.pranit.tenant.tenancy.internal.domain.entity.TenantStatus;

import java.util.UUID;

/**
 * Application service contract for tenant registration, approval, lifecycle transitions,
 * and querying.
 */
public interface TenantService {

    /**
     * Registers a new organization in {@code PENDING} state inside {@code platform.tenants}.
     *
     * @param request validated tenant registration payload
     * @return newly created {@link TenantResponse}
     */
    TenantResponse registerTenant(TenantRegisterRequest request);

    /**
     * Transitions a {@code PENDING} tenant to {@code PROVISIONING} and triggers asynchronous
     * schema creation, Flyway migration, role/permission seeding, and admin migration.
     *
     * @param tenantId target tenant identifier
     * @return updated {@link TenantResponse} in {@code PROVISIONING} status
     */
    TenantResponse approveTenant(UUID tenantId);

    /**
     * Activates an {@code APPROVED}, {@code SUSPENDED}, or {@code INACTIVE} tenant.
     */
    TenantResponse activateTenant(UUID tenantId);

    /**
     * Deactivates an {@code ACTIVE} tenant.
     */
    TenantResponse deactivateTenant(UUID tenantId);

    /**
     * Suspends an {@code ACTIVE} or {@code INACTIVE} tenant.
     */
    TenantResponse suspendTenant(UUID tenantId);

    /**
     * Returns a paginated, keyword- and status-filtered listing of non-deleted tenants.
     */
    PageResponse<TenantResponse> findAllTenants(
            int page, int size, String keyword, TenantStatus status, String sortBy, String sortDirection
    );

    /**
     * Returns the tenant bound to the active {@code TenantContext}.
     */
    TenantResponse getCurrentTenant();
}
