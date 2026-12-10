package com.pranit.tenant.security.api;

import java.time.Instant;
import java.util.UUID;

/**
 * Public token revocation contract backed by Redis for immediate access-token invalidation.
 */
public interface TokenRevocationService {

    void revokeAccessToken(String jti, Instant expiresAt);

    void revokeAllUserAccessTokens(UUID tenantId, UUID userId);

    boolean isAccessTokenRevoked(String jti, UUID tenantId, UUID userId, Instant issuedAt);
}
