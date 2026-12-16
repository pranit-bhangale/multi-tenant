package com.pranit.tenant.identity.api;

import lombok.Builder;

import java.util.Set;
import java.util.UUID;

/**
 * Lightweight immutable user projection exposed via {@code identity::api}.
 */
@Builder
public record UserSummary(
        UUID id,
        String username,
        String email,
        boolean enabled,
        boolean deleted,
        Set<RoleName> roles
) {
    public UserSummary {
        roles = roles == null ? Set.of() : Set.copyOf(roles);
    }
}
