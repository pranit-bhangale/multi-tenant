package com.pranit.tenant;

import com.pranit.tenant.auth.internal.repository.RefreshTokenJpaRepository;
import com.pranit.tenant.auth.internal.scheduler.RefreshTokenPruningJob;
import com.pranit.tenant.security.internal.config.SecurityConfiguration;
import com.pranit.tenant.security.internal.filter.AuthRateLimitFilter;
import com.pranit.tenant.security.internal.filter.JwtAuthenticationFilter;
import com.pranit.tenant.security.internal.properties.CorsProperties;
import com.pranit.tenant.security.internal.properties.RateLimitProperties;
import com.pranit.tenant.security.internal.ratelimit.RateLimiterService;
import com.pranit.tenant.security.internal.ratelimit.RateLimiterService.RateLimitDecision;
import com.pranit.tenant.security.internal.ratelimit.RedisRateLimiterService;
import com.pranit.tenant.shared.api.event.TenantProvisioningEvent;
import com.pranit.tenant.shared.api.exception.RateLimitExceededException;
import com.pranit.tenant.tenancy.api.TenantContext;
import com.pranit.tenant.tenancy.api.TenantSchemaResolver;
import com.pranit.tenant.tenancy.api.TenantSchemaResolver.ResolvedTenant;
import com.pranit.tenant.tenancy.internal.infrastructure.lock.ProvisioningLockManager.LockHandle;
import com.pranit.tenant.tenancy.internal.infrastructure.lock.RedisProvisioningLockManager;
import com.pranit.tenant.tenancy.internal.infrastructure.sse.ProvisioningSseEventBridge;
import com.pranit.tenant.tenancy.internal.infrastructure.sse.TenantSseEmitterService;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Verifies distributed Redis state and edge protection:
 * - Redis atomic rate limiting on {@code /api/auth/*} and HTTP 429 {@link RateLimitExceededException}
 * - Explicit {@code CorsConfigurationSource} supporting cross-origin cookies while rejecting wildcard + credentials
 * - Redis distributed provisioning locks ({@code SET NX PX} + owner Lua unlock)
 * - Redis Pub/Sub SSE event bridge across instances
 * - PostgreSQL refresh-token pruning across {@code platform} and provisioned tenant schemas
 */
class EdgeProtectionAndDistributedStateTest {

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void rateLimitFilterEnforcesLimitAndSetsHeaders() throws Exception {
        final RateLimiterService rateLimiter = mock(RateLimiterService.class);
        final HandlerExceptionResolver exceptionResolver = mock(HandlerExceptionResolver.class);
        final FilterChain chain = mock(FilterChain.class);
        final RateLimitProperties props = new RateLimitProperties(true, 5, 60, false);

        when(rateLimiter.tryConsume(eq("auth:/api/auth/login:127.0.0.1"), eq(5), eq(Duration.ofSeconds(60))))
                .thenReturn(new RateLimitDecision(true, 5, 4, 0))
                .thenReturn(new RateLimitDecision(false, 5, 0, 42));

        final AuthRateLimitFilter filter = new AuthRateLimitFilter(rateLimiter, props, exceptionResolver);

        final MockHttpServletRequest allowedReq = new MockHttpServletRequest("POST", "/api/auth/login");
        allowedReq.setRemoteAddr("127.0.0.1");
        final MockHttpServletResponse allowedRes = new MockHttpServletResponse();
        filter.doFilter(allowedReq, allowedRes, chain);

        verify(chain).doFilter(allowedReq, allowedRes);
        assertThat(allowedRes.getHeader("X-RateLimit-Limit")).isEqualTo("5");
        assertThat(allowedRes.getHeader("X-RateLimit-Remaining")).isEqualTo("4");

        final MockHttpServletRequest blockedReq = new MockHttpServletRequest("POST", "/api/auth/login");
        blockedReq.setRemoteAddr("127.0.0.1");
        final MockHttpServletResponse blockedRes = new MockHttpServletResponse();
        filter.doFilter(blockedReq, blockedRes, chain);

        verify(chain, times(1)).doFilter(any(), any());
        assertThat(blockedRes.getHeader(HttpHeaders.RETRY_AFTER)).isEqualTo("42");
        final ArgumentCaptor<Exception> exCaptor = ArgumentCaptor.forClass(Exception.class);
        verify(exceptionResolver).resolveException(eq(blockedReq), eq(blockedRes), isNull(), exCaptor.capture());
        assertThat(exCaptor.getValue()).isInstanceOf(RateLimitExceededException.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    void redisRateLimiterExecutesLuaScriptAndFailsOpenWhenRedisDown() {
        final StringRedisTemplate redis = mock(StringRedisTemplate.class);
        when(redis.execute(any(RedisScript.class), anyList(), anyString()))
                .thenReturn(List.of(1L, 60L))
                .thenReturn(List.of(3L, 45L));

        final RedisRateLimiterService service = new RedisRateLimiterService(redis);
        final var first = service.tryConsume("auth:/api/auth/login:1.2.3.4", 2, Duration.ofSeconds(60));
        assertThat(first.allowed()).isTrue();
        assertThat(first.remaining()).isEqualTo(1);

        final var exceeded = service.tryConsume("auth:/api/auth/login:1.2.3.4", 2, Duration.ofSeconds(60));
        assertThat(exceeded.allowed()).isFalse();
        assertThat(exceeded.retryAfterSeconds()).isEqualTo(45L);

        when(redis.execute(any(RedisScript.class), anyList(), anyString()))
                .thenThrow(new IllegalStateException("Redis connection refused"));
        final var fallback = service.tryConsume("auth:/api/auth/login:1.2.3.4", 2, Duration.ofSeconds(60));
        assertThat(fallback.allowed()).isTrue();
    }

    @Test
    void corsConfigurationSupportsExplicitOriginsWithCredentialsAndRejectsWildcard() {
        final JwtAuthenticationFilter jwtFilter = mock(JwtAuthenticationFilter.class);
        final RateLimiterService rateLimiter = mock(RateLimiterService.class);
        final HandlerExceptionResolver resolver = mock(HandlerExceptionResolver.class);

        final SecurityConfiguration validConfig = new SecurityConfiguration(
                jwtFilter,
                mock(Filter.class),
                rateLimiter,
                new RateLimitProperties(true, 20, 60, false),
                new CorsProperties(
                        List.of("https://app.example.com"),
                        List.of("GET", "POST"),
                        List.of("Content-Type", "X-API-Version", "X-Tenant-Id"),
                        List.of("Set-Cookie"),
                        true,
                        1800
                ),
                resolver
        );
        final CorsConfiguration cors = validConfig.corsConfigurationSource()
                .getCorsConfiguration(new MockHttpServletRequest("GET", "/api/users"));
        assertThat(cors).isNotNull();
        assertThat(cors.getAllowedOrigins()).containsExactly("https://app.example.com");
        assertThat(cors.getAllowCredentials()).isTrue();

        final SecurityConfiguration invalidConfig = new SecurityConfiguration(
                jwtFilter,
                mock(Filter.class),
                rateLimiter,
                new RateLimitProperties(true, 20, 60, false),
                new CorsProperties(List.of("*"), null, null, null, true, 3600),
                resolver
        );
        assertThatThrownBy(invalidConfig::corsConfigurationSource)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("allowCredentials");
    }

    @Test
    @SuppressWarnings("unchecked")
    void redisProvisioningLockAcquiresAndReleasesWithLuaScript() throws Exception {
        final StringRedisTemplate redis = mock(StringRedisTemplate.class);
        final ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(valueOps);

        final UUID tenantId = UUID.randomUUID();
        when(valueOps.setIfAbsent(eq("tenant:provisioning:lock:" + tenantId), anyString(), any(Duration.class)))
                .thenReturn(true);

        final RedisProvisioningLockManager lockManager = new RedisProvisioningLockManager(redis);
        final Optional<LockHandle> handle = lockManager.tryAcquire(tenantId, Duration.ofSeconds(1));
        assertThat(handle).isPresent();

        handle.get().close();
        verify(redis).execute(any(RedisScript.class), eq(List.of("tenant:provisioning:lock:" + tenantId)), anyString());
    }

    @Test
    void sseBridgePublishesToRedisPubSubAndDispatchesOnReceive() {
        final TenantSseEmitterService sseService = mock(TenantSseEmitterService.class);
        final StringRedisTemplate redis = mock(StringRedisTemplate.class);
        final ProvisioningSseEventBridge bridge = new ProvisioningSseEventBridge(sseService, redis);

        final UUID tenantId = UUID.randomUUID();
        final TenantProvisioningEvent event = TenantProvisioningEvent.Activated.builder()
                .tenantId(tenantId)
                .schemaName("tenant_acme")
                .message("Activated")
                .occurredAt(Instant.parse("2026-12-13T12:00:00Z"))
                .build();

        bridge.onProvisioningEvent(event);

        final ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(redis).convertAndSend(eq(ProvisioningSseEventBridge.CHANNEL), jsonCaptor.capture());
        verify(sseService, never()).dispatchEvent(any());

        bridge.onRedisMessage(jsonCaptor.getValue());
        verify(sseService).dispatchEvent(event);
    }

    @Test
    void refreshTokenPruningJobIteratesPlatformAndProvisionedTenants() {
        final RefreshTokenJpaRepository repo = mock(RefreshTokenJpaRepository.class);
        final TenantSchemaResolver resolver = mock(TenantSchemaResolver.class);
        final PlatformTransactionManager txManager = mock(PlatformTransactionManager.class);
        when(txManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());

        final UUID tenantId = UUID.randomUUID();
        when(resolver.findAllProvisionedTenants()).thenReturn(List.of(
                new ResolvedTenant(tenantId, "acme", "tenant_acme", "ACTIVE", true)
        ));
        when(repo.deleteExpiredOrStaleRevoked(any(Instant.class))).thenReturn(2);

        final RefreshTokenPruningJob job = new RefreshTokenPruningJob(repo, resolver, txManager);
        job.pruneExpiredTokens();

        verify(repo, times(2)).deleteExpiredOrStaleRevoked(any(Instant.class));
        assertThat(TenantContext.getCurrentTenant()).isNull();
        assertThat(TenantContext.getCurrentSchema()).isNull();
    }
}
