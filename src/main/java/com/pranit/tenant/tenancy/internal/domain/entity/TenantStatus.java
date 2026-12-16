package com.pranit.tenant.tenancy.internal.domain.entity;

import java.util.EnumSet;
import java.util.Set;

/**
 * Lifecycle state machine for a tenant registered in {@code platform.tenants}.
 */
public enum TenantStatus {
    PENDING,
    PROVISIONING,
    APPROVED,
    ACTIVE,
    SUSPENDED,
    INACTIVE;

    /**
     * Evaluates whether transitioning from this state to {@code target} is valid.
     *
     * @param target desired next status
     * @return {@code true} if the transition is permitted
     */
    public boolean canTransitionTo(final TenantStatus target) {
        if (target == null) return false;
        return allowedTargets().contains(target);
    }

    /**
     * @return {@code true} strictly when the tenant is operational ({@link #ACTIVE})
     */
    public boolean isOperational() {
        return this == ACTIVE;
    }

    private Set<TenantStatus> allowedTargets() {
        return switch (this) {
            case PENDING -> EnumSet.of(PROVISIONING);
            case PROVISIONING -> EnumSet.of(APPROVED, PENDING);
            case APPROVED -> EnumSet.of(ACTIVE);
            case ACTIVE -> EnumSet.of(INACTIVE, SUSPENDED);
            case INACTIVE -> EnumSet.of(ACTIVE, SUSPENDED);
            case SUSPENDED -> EnumSet.of(ACTIVE);
        };
    }
}
