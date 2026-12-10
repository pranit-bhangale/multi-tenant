package com.pranit.tenant.identity.api;

import lombok.Getter;

/**
 * Constant permission definitions seeded into tenant schemas (and platform governance
 * permissions seeded exclusively into the {@code platform} schema).
 *
 * <p>Permissions are assigned exclusively to {@code Role} entities (never directly to users).</p>
 */
@Getter
public enum PermissionName {

    USER_READ("Read user profiles and directory entries", false),
    USER_CREATE("Create new users inside the tenant", false),
    USER_UPDATE("Update user details and role assignments", false),
    USER_DELETE("Soft-delete users inside the tenant", false),
    USER_HARD_DELETE("Permanently delete users from tenant DB", false),
    ROLE_READ("Read tenant roles and permission matrix", false),
    ROLE_MANAGE("Assign permissions to tenant roles", false),
    REPORT_VIEW("Execute analytical RBAC and tenant reports", false),
    REPORT_EXPORT("Export analytical reports", false),

    TENANT_READ("Inspect platform tenant registry", true),
    TENANT_APPROVE("Approve pending tenants and provision tenant schemas", true),
    TENANT_MANAGE("Activate, deactivate, or suspend tenants", true);

    private final String description;
    private final boolean platformOnly;

    PermissionName(final String description, final boolean platformOnly) {
        this.description = description;
        this.platformOnly = platformOnly;
    }
}
