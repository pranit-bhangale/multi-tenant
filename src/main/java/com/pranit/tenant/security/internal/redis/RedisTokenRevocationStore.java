package com.pranit.tenant.security.internal.redis;

import com.pranit.tenant.security.api.TokenRevocationService;
import com.pranit.tenant.security.internal.properties.JwtProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Redis-backed {@link TokenRevocationService} ensuring logged-out access tokens and
 * compromised or mutated user sessions (both platform and tenant-scoped) are rejected immediately.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public final class RedisTokenRevocationStore implements TokenRevocationService {

    private static final String ACCESS_KEY_PREFIX = "auth:revoked:access:";
    private static final String USER_CUTOFF_PREFIX = "auth:revoked:user:";
    private static final String PLATFORM_SCOPE = "platform";

    private final StringRedisTemplate redisTemplate;
    private final JwtProperties jwtProperties;

    @Override
    public void revokeAccessToken(final String jti, final Instant expiresAt) {
        if (jti == null || jti.isBlank() || expiresAt == null) return;
        final Duration remainingTtl = Duration.between(Instant.now(), expiresAt);
        if (remainingTtl.isNegative() || remainingTtl.isZero()) return;
        redisTemplate.opsForValue().set(ACCESS_KEY_PREFIX + jti, "revoked", remainingTtl);
        log.debug("Revoked access token jti={} in Redis with ttl={}s", jti, remainingTtl.toSeconds());
    }

    @Override
    public void revokeAllUserAccessTokens(final UUID tenantId, final UUID userId) {
        final Duration ttl = Duration.ofSeconds(jwtProperties.accessTokenTtlSeconds());
        if (userId == null || ttl.isNegative() || ttl.isZero()) return;
        final String scope = resolveScope(tenantId);
        final String key = USER_CUTOFF_PREFIX + scope + ":" + userId;
        redisTemplate.opsForValue().set(key, String.valueOf(Instant.now().toEpochMilli()), ttl);
        log.debug("Recorded user access-token revocation cutoff in Redis for scope={}, userId={}", scope, userId);
    }

    @Override
    public boolean isAccessTokenRevoked(
            final String jti, final UUID tenantId, final UUID userId, final Instant issuedAt
    ) {
        if (jti != null && Boolean.TRUE.equals(redisTemplate.hasKey(ACCESS_KEY_PREFIX + jti))) return true;
        if (userId != null && issuedAt != null) {
            final String cutoffRaw = redisTemplate.opsForValue()
                    .get(USER_CUTOFF_PREFIX + resolveScope(tenantId) + ":" + userId);
            if (cutoffRaw != null && !cutoffRaw.isBlank()) {
                try {
                    final long cutoffMillis = Long.parseLong(cutoffRaw.trim());
                    return issuedAt.toEpochMilli() <= cutoffMillis;
                } catch (final NumberFormatException ex) {
                    log.warn("Invalid cutoff timestamp '{}' for userId={}; failing closed.", cutoffRaw, userId);
                    return true;
                }
            }
        }
        return false;
    }

    private String resolveScope(final UUID tenantId) {
        return tenantId == null ? PLATFORM_SCOPE : tenantId.toString();
    }
}
