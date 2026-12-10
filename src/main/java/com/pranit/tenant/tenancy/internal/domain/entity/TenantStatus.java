package com.pranit.tenant.tenancy.internal.domain.entity;

/**
 * Lifecycle state machine for a tenant registered in {@code platform.tenants}.
 */
public enum TenantStatus {
    PENDING,
    PROVISIONING,
    APPROVED,
    ACTIVE,
    SUSPENDED,
    INACTIVE
}
