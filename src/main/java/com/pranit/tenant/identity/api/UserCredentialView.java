package com.pranit.tenant.identity.api;

import lombok.Builder;

import java.util.Set;
import java.util.UUID;

/**
 * Immutable authentication projection exposed by {@code identity::api} so the {@code auth}
 * module can verify credentials and issue JWT claims in a single N+1-free query without
 * accessing internal JPA entities.
 */
@Builder
public record UserCredentialView(
        UUID id,
        String username,
        String email,
        String passwordHash,
        boolean enabled,
        boolean deleted,
        Set<RoleName> roles,
        Set<PermissionName> permissions
) {
    public UserCredentialView {
        roles = roles == null ? Set.of() : Set.copyOf(roles);
        permissions = permissions == null ? Set.of() : Set.copyOf(permissions);
    }
}
