package com.pranit.tenant.identity.application.dto;

import com.pranit.tenant.identity.api.PermissionName;
import com.pranit.tenant.identity.api.RoleName;
import lombok.Builder;

import java.util.Set;
import java.util.UUID;

/**
 * Immutable DTO representing a tenant-scoped role and its assigned permissions.
 */
@Builder
public record RoleResponse(
        UUID id,
        RoleName name,
        String description,
        Set<PermissionName> permissions
) {
    public RoleResponse {
        permissions = permissions == null ? Set.of() : Set.copyOf(permissions);
    }
}
