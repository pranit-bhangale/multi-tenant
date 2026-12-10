package com.pranit.tenant.identity.api;

import lombok.Getter;

import java.util.EnumSet;
import java.util.Set;

/**
 * Constant role definitions. {@link #PLATFORM_ADMIN} exists solely in the {@code platform}
 * schema, whereas tenant roles are seeded exclusively inside each tenant schema.
 */
@Getter
public enum RoleName {

    PLATFORM_ADMIN(
            "Platform administrator governing tenant onboarding and lifecycle",
            true,
            EnumSet.of(
                    PermissionName.TENANT_READ,
                    PermissionName.TENANT_APPROVE,
                    PermissionName.TENANT_MANAGE
            )
    ),
    TENANT_ADMIN(
            "Full administrative control within the tenant schema",
            false,
            EnumSet.of(
                    PermissionName.USER_READ,
                    PermissionName.USER_CREATE,
                    PermissionName.USER_UPDATE,
                    PermissionName.USER_DELETE,
                    PermissionName.USER_HARD_DELETE,
                    PermissionName.ROLE_READ,
                    PermissionName.ROLE_MANAGE,
                    PermissionName.REPORT_VIEW,
                    PermissionName.REPORT_EXPORT
            )
    ),
    MANAGER(
            "Manage users and view analytical reports",
            false,
            EnumSet.of(
                    PermissionName.USER_READ,
                    PermissionName.USER_CREATE,
                    PermissionName.USER_UPDATE,
                    PermissionName.USER_DELETE,
                    PermissionName.ROLE_READ,
                    PermissionName.REPORT_VIEW
            )
    ),
    ANALYST(
            "Read directory and execute jOOQ analytical reports",
            false,
            EnumSet.of(
                    PermissionName.USER_READ,
                    PermissionName.ROLE_READ,
                    PermissionName.REPORT_VIEW,
                    PermissionName.REPORT_EXPORT
            )
    ),
    USER(
            "Standard tenant user with read-only access",
            false,
            EnumSet.of(PermissionName.USER_READ)
    );

    private final String description;
    private final boolean platformOnly;
    private final Set<PermissionName> defaultPermissions;

    RoleName(
            final String description,
            final boolean platformOnly,
            final Set<PermissionName> defaultPermissions
    ) {
        this.description = description;
        this.platformOnly = platformOnly;
        this.defaultPermissions = Set.copyOf(defaultPermissions);
    }
}
