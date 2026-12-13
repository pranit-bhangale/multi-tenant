package com.pranit.tenant.tenancy.internal.infrastructure.cache;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/**
 * Redis-backed cache for tenant activation state ({@code tenant:active:<tenantId>}) with
 * deterministic invalidation on lifecycle transitions and graceful fallback to PostgreSQL
 * if Redis is temporarily unreachable.
 */
@Slf4j
@Component
public final class TenantStatusCache {

    private static final String KEY_PREFIX = "tenant:active:";
    private static final Duration CACHE_TTL = Duration.ofSeconds(30);

    private final @Nullable StringRedisTemplate redisTemplate;

    @Autowired
    public TenantStatusCache(final ObjectProvider<StringRedisTemplate> redisTemplateProvider) {
        this(redisTemplateProvider.getIfAvailable());
    }

    public TenantStatusCache(final @Nullable StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public Optional<Boolean> getCachedActive(final UUID tenantId) {
        if (tenantId == null || redisTemplate == null) return Optional.empty();
        try {
            final String value = redisTemplate.opsForValue().get(KEY_PREFIX + tenantId);
            if (value == null) return Optional.empty();
            return Optional.of(Boolean.parseBoolean(value));
        } catch (final RuntimeException ex) {
            log.debug("Redis tenant status cache read skipped for {}: {}", tenantId, ex.getMessage());
            return Optional.empty();
        }
    }

    public void putActive(final UUID tenantId, final boolean active) {
        if (tenantId == null || redisTemplate == null) return;
        try {
            redisTemplate.opsForValue().set(KEY_PREFIX + tenantId, Boolean.toString(active), CACHE_TTL);
        } catch (final RuntimeException ex) {
            log.debug("Redis tenant status cache write skipped for {}: {}", tenantId, ex.getMessage());
        }
    }

    public void evict(final UUID tenantId) {
        if (tenantId == null || redisTemplate == null) return;
        try {
            redisTemplate.delete(KEY_PREFIX + tenantId);
        } catch (final RuntimeException ex) {
            log.debug("Redis tenant status cache eviction skipped for {}: {}", tenantId, ex.getMessage());
        }
    }
}
