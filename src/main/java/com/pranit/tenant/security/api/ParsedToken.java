package com.pranit.tenant.security.api;

import com.pranit.tenant.identity.api.PermissionName;
import com.pranit.tenant.identity.api.RoleName;
import lombok.Builder;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/**
 * Immutable representation of validated JWT claims returned by {@link JwtTokenService}.
 *
 * <p>{@code tenantId} is {@code null} for platform-level tokens targeting {@code platform} schema.</p>
 */
@Builder
public record ParsedToken(
        String jti,
        UUID userId,
        UUID tenantId,
        String schemaName,
        String username,
        String email,
        String tokenType,
        Instant issuedAt,
        Instant expiresAt,
        Set<RoleName> roles,
        Set<PermissionName> permissions
) {
    public static final String TYPE_ACCESS = "ACCESS";
    public static final String TYPE_REFRESH = "REFRESH";

    public ParsedToken {
        roles = roles == null ? Set.of() : Set.copyOf(roles);
        permissions = permissions == null ? Set.of() : Set.copyOf(permissions);
    }

    public boolean isAccessToken() {
        return TYPE_ACCESS.equals(tokenType);
    }

    public boolean isRefreshToken() {
        return TYPE_REFRESH.equals(tokenType);
    }
}
