package com.pranit.tenant.auth.application.dto;

import com.pranit.tenant.identity.api.PermissionName;
import com.pranit.tenant.identity.api.RoleName;
import lombok.Builder;

import java.util.Set;
import java.util.UUID;

/**
 * Immutable session metadata returned in the response body on login and token refresh.
 *
 * <p>Actual JWT access and refresh tokens are delivered exclusively via {@code HttpOnly}
 * cookies and are intentionally omitted from the JSON response body.</p>
 */
@Builder
public record AuthTokenResponse(
        long expiresInSeconds,
        UUID tenantId,
        String schemaName,
        String username,
        Set<RoleName> roles,
        Set<PermissionName> permissions
) {
    public AuthTokenResponse {
        roles = roles == null ? Set.of() : Set.copyOf(roles);
        permissions = permissions == null ? Set.of() : Set.copyOf(permissions);
    }
}
