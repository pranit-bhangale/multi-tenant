package com.pranit.tenant.identity.application.dto;

import com.pranit.tenant.identity.api.PermissionName;
import com.pranit.tenant.identity.api.RoleName;
import lombok.Builder;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/**
 * Immutable DTO representing a tenant user, assigned roles, and effective role-derived permissions.
 */
@Builder
public record UserResponse(
        UUID id,
        String username,
        String email,
        boolean enabled,
        boolean deleted,
        Set<RoleName> roles,
        Set<PermissionName> effectivePermissions,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {
    public UserResponse {
        roles = roles == null ? Set.of() : Set.copyOf(roles);
        effectivePermissions = effectivePermissions == null ? Set.of() : Set.copyOf(effectivePermissions);
    }
}
