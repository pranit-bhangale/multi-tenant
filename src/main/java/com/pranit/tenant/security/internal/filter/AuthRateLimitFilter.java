package com.pranit.tenant.security.internal.filter;

import com.pranit.tenant.security.internal.properties.RateLimitProperties;
import com.pranit.tenant.security.internal.ratelimit.RateLimiterService;
import com.pranit.tenant.security.internal.ratelimit.RateLimiterService.RateLimitDecision;
import com.pranit.tenant.shared.api.exception.RateLimitExceededException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.jspecify.annotations.NonNull;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Distributed Redis rate-limiting filter protecting {@code /api/auth/*} endpoints against
 * brute-force and token-rotation abuse. Registered inside {@code SecurityConfiguration}
 * after CORS so {@code 429 Too Many Requests} responses preserve CORS headers.
 */
public final class AuthRateLimitFilter extends OncePerRequestFilter {

    private static final List<String> RATE_LIMITED_PATHS = List.of(
            "/api/auth/login",
            "/api/auth/register",
            "/api/auth/refresh",
            "/api/auth/logout"
    );

    private final RateLimiterService rateLimiterService;
    private final RateLimitProperties properties;
    private final HandlerExceptionResolver exceptionResolver;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    public AuthRateLimitFilter(
            final RateLimiterService rateLimiterService,
            final RateLimitProperties properties,
            final HandlerExceptionResolver exceptionResolver
    ) {
        this.rateLimiterService = rateLimiterService;
        this.properties = properties;
        this.exceptionResolver = exceptionResolver;
    }

    @Override
    protected boolean shouldNotFilter(final @NonNull HttpServletRequest request) {
        if (!properties.enabled() || HttpMethod.OPTIONS.matches(request.getMethod())) return true;
        final String path = resolveRequestPath(request);
        return RATE_LIMITED_PATHS.stream().noneMatch(pattern -> pathMatcher.match(pattern, path));
    }

    @Override
    protected void doFilterInternal(
            final @NonNull HttpServletRequest request,
            final @NonNull HttpServletResponse response,
            final @NonNull FilterChain filterChain
    ) throws ServletException, IOException {
        final String path = resolveRequestPath(request);
        final String clientIp = resolveClientIp(request);
        final String bucketKey = "auth:" + path + ":" + clientIp;

        final RateLimitDecision decision = rateLimiterService.tryConsume(
                bucketKey,
                properties.authMaxRequests(),
                Duration.ofSeconds(properties.windowSeconds())
        );

        response.setHeader("X-RateLimit-Limit", String.valueOf(decision.limit()));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(decision.remaining()));

        if (!decision.allowed()) {
            response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(decision.retryAfterSeconds()));
            exceptionResolver.resolveException(
                    request,
                    response,
                    null,
                    new RateLimitExceededException(
                            "Too many authentication requests. Retry after " + decision.retryAfterSeconds() + " seconds.",
                            Map.of(
                                    "path", path,
                                    "retryAfterSeconds", decision.retryAfterSeconds()
                            )
                    )
            );
            return;
        }

        filterChain.doFilter(request, response);
    }

    private String resolveClientIp(final HttpServletRequest request) {
        if (properties.trustProxyHeaders()) {
            final String forwarded = request.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                final int comma = forwarded.indexOf(',');
                return (comma > 0 ? forwarded.substring(0, comma) : forwarded).trim();
            }
        }
        final String remoteAddr = request.getRemoteAddr();
        return (remoteAddr == null || remoteAddr.isBlank()) ? "unknown" : remoteAddr;
    }

    private String resolveRequestPath(final HttpServletRequest request) {
        final String servletPath = request.getServletPath();
        return (servletPath != null && !servletPath.isBlank()) ? servletPath : request.getRequestURI();
    }
}
