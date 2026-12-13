package com.pranit.tenant.tenancy.internal.infrastructure.lock;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Distributed {@link ProvisioningLockManager} backed by Redis atomic {@code SET NX PX}
 * with an owner-verified Lua unlock script, preventing concurrent provisioning of the
 * same tenant across horizontally scaled application instances.
 *
 * <p>Falls back to {@link LocalProvisioningLockManager} if {@link StringRedisTemplate}
 * is absent or Redis is temporarily unreachable.</p>
 */
@Slf4j
@Component
public final class RedisProvisioningLockManager implements ProvisioningLockManager {

    private static final String KEY_PREFIX = "tenant:provisioning:lock:";
    private static final Duration LOCK_TTL = Duration.ofMinutes(5);
    private static final long RETRY_SLEEP_MS = 50L;
    private static final DefaultRedisScript<Long> UNLOCK_SCRIPT = buildUnlockScript();

    private final @Nullable StringRedisTemplate redisTemplate;
    private final LocalProvisioningLockManager localFallback = new LocalProvisioningLockManager();

    @Autowired
    public RedisProvisioningLockManager(final ObjectProvider<StringRedisTemplate> redisTemplateProvider) {
        this(redisTemplateProvider.getIfAvailable());
    }

    public RedisProvisioningLockManager(final @Nullable StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    private static DefaultRedisScript<Long> buildUnlockScript() {
        final DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setResultType(Long.class);
        script.setScriptText("""
                if redis.call('get', KEYS[1]) == ARGV[1] then
                    return redis.call('del', KEYS[1])
                else
                    return 0
                end
                """);
        return script;
    }

    @Override
    public Optional<LockHandle> tryAcquire(final UUID tenantId, final Duration timeout) throws InterruptedException {
        if (redisTemplate == null) return localFallback.tryAcquire(tenantId, timeout);
        final String key = KEY_PREFIX + tenantId;
        final String ownerToken = UUID.randomUUID().toString();
        final long deadlineNanos = System.nanoTime() + timeout.toNanos();
        while (true) {
            try {
                final Boolean acquired = redisTemplate.opsForValue().setIfAbsent(key, ownerToken, LOCK_TTL);
                if (Boolean.TRUE.equals(acquired)) {
                    return Optional.of(() -> releaseQuietly(redisTemplate, key, ownerToken));
                }
            } catch (final RuntimeException ex) {
                log.warn("Redis provisioning lock unavailable for tenant {}; falling back to local lock: {}",
                        tenantId, ex.getMessage());
                return localFallback.tryAcquire(tenantId, timeout);
            }
            if (System.nanoTime() >= deadlineNanos) return Optional.empty();
            Thread.sleep(RETRY_SLEEP_MS);
        }
    }

    private void releaseQuietly(final StringRedisTemplate redis, final String key, final String ownerToken) {
        try {
            redis.execute(UNLOCK_SCRIPT, List.of(key), ownerToken);
        } catch (final RuntimeException ex) {
            log.warn("Failed to release Redis provisioning lock {}: {}", key, ex.getMessage());
        }
    }
}
