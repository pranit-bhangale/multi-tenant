package com.pranit.tenant.security.internal.ratelimit;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;

/**
 * Redis-backed atomic fixed-window {@link RateLimiterService} using a Lua script
 * so {@code INCR} and initial {@code EXPIRE} execute atomically across all nodes.
 */
@Slf4j
@Service
public final class RedisRateLimiterService implements RateLimiterService {

    private static final String KEY_PREFIX = "rate:limit:";
    private static final DefaultRedisScript<List<Long>> FIXED_WINDOW_SCRIPT = buildScript();

    private final @Nullable StringRedisTemplate redisTemplate;

    @Autowired
    public RedisRateLimiterService(final ObjectProvider<StringRedisTemplate> redisTemplateProvider) {
        this(redisTemplateProvider.getIfAvailable());
    }

    public RedisRateLimiterService(final @Nullable StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public RateLimitDecision tryConsume(final String key, final int limit, final Duration window) {
        if (limit <= 0 || window.isNegative() || window.isZero() || redisTemplate == null) {
            return new RateLimitDecision(true, limit, limit, 0L);
        }
        try {
            final List<Long> result = redisTemplate.execute(
                    FIXED_WINDOW_SCRIPT,
                    List.of(KEY_PREFIX + key),
                    String.valueOf(Math.max(1L, window.toSeconds()))
            );
            if (result == null || result.size() < 2) {
                return new RateLimitDecision(true, limit, limit, 0L);
            }
            final long current = result.get(0);
            final long ttlSeconds = Math.max(1L, result.get(1));
            final boolean allowed = current <= limit;
            final int remaining = (int) Math.max(0L, limit - current);
            return new RateLimitDecision(allowed, limit, remaining, allowed ? 0L : ttlSeconds);
        } catch (final RuntimeException ex) {
            log.warn("Redis rate limiter unavailable for key '{}'; allowing request: {}", key, ex.getMessage());
            return new RateLimitDecision(true, limit, limit, 0L);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static DefaultRedisScript<List<Long>> buildScript() {
        final DefaultRedisScript<List<Long>> script = new DefaultRedisScript<>();
        script.setResultType((Class) List.class);
        script.setScriptText("""
                local current = redis.call('INCR', KEYS[1])
                if current == 1 then
                    redis.call('EXPIRE', KEYS[1], tonumber(ARGV[1]))
                end
                local ttl = redis.call('TTL', KEYS[1])
                if ttl < 0 then
                    ttl = tonumber(ARGV[1])
                    redis.call('EXPIRE', KEYS[1], ttl)
                end
                return {current, ttl}
                """);
        return script;
    }
}
