package com.pranit.tenant.security.internal.filter;

import com.pranit.tenant.security.api.JwtTokenService;
import com.pranit.tenant.security.api.ParsedToken;
import com.pranit.tenant.security.api.TokenCookieService;
import com.pranit.tenant.security.api.TokenRevocationService;
import com.pranit.tenant.security.api.UserDetail;
import com.pranit.tenant.shared.api.exception.InvalidTenantStateException;
import com.pranit.tenant.shared.api.exception.UnauthorizedAccessException;
import com.pranit.tenant.tenancy.api.TenantContext;
import com.pranit.tenant.tenancy.api.TenantSchemaResolver;
import com.pranit.tenant.tenancy.api.TenantValidationService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Validates RS256 access tokens, verifies Redis revocation status, enforces strict tenant
 * binding between request headers and JWT claims, initializes {@link TenantContext} when absent,
 * and binds {@link UserDetail} as the Spring Security authentication principal.
 */
@Slf4j
@Component
public final class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final List<String> PUBLIC_PATHS = List.of(
            "/api/auth/login",
            "/api/auth/register",
            "/api/auth/refresh",
            "/api/auth/logout",
            "/api/tenants/register",
            "/api/tenants/*/events",
            "/swagger-ui/**",
            "/v3/api-docs/**",
            "/actuator/health",
            "/actuator/info"
    );

    private final TokenCookieService tokenCookieService;
    private final JwtTokenService jwtTokenService;
    private final TokenRevocationService tokenRevocationService;
    private final TenantSchemaResolver tenantSchemaResolver;
    private final TenantValidationService tenantValidationService;
    private final HandlerExceptionResolver exceptionResolver;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    public JwtAuthenticationFilter(
            final TokenCookieService tokenCookieService,
            final JwtTokenService jwtTokenService,
            final TokenRevocationService tokenRevocationService,
            final TenantSchemaResolver tenantSchemaResolver,
            final TenantValidationService tenantValidationService,
            @Qualifier("handlerExceptionResolver") final HandlerExceptionResolver exceptionResolver
    ) {
        this.tokenCookieService = tokenCookieService;
        this.jwtTokenService = jwtTokenService;
        this.tokenRevocationService = tokenRevocationService;
        this.tenantSchemaResolver = tenantSchemaResolver;
        this.tenantValidationService = tenantValidationService;
        this.exceptionResolver = exceptionResolver;
    }

    @Override
    protected boolean shouldNotFilter(final @NonNull HttpServletRequest request) {
        final String path = resolveRequestPath(request);
        return PUBLIC_PATHS.stream().anyMatch(pattern -> pathMatcher.match(pattern, path));
    }

    @Override
    protected void doFilterInternal(
            final @NonNull HttpServletRequest request,
            final @NonNull HttpServletResponse response,
            final @NonNull FilterChain filterChain
    ) throws ServletException, IOException {
        final TenantContext.Snapshot previousContext = TenantContext.capture();
        try {
            final String token = tokenCookieService.resolveAccessToken(request).orElse(null);
            if (token == null) {
                filterChain.doFilter(request, response);
                return;
            }

            final ParsedToken parsed = jwtTokenService.parseAndValidate(token);
            if (!parsed.isAccessToken()) {
                throw new UnauthorizedAccessException("Token is not an access token.");
            }

            if (tokenRevocationService.isAccessTokenRevoked(
                    parsed.jti(), parsed.tenantId(), parsed.userId(), parsed.issuedAt())) {
                throw new UnauthorizedAccessException("Access token has been revoked.");
            }

            if (parsed.tenantId() != null && !tenantValidationService.isTenantActive(parsed.tenantId())) {
                throw new InvalidTenantStateException(
                        "Tenant is not active. Platform admin activation is required.");
            }

            final UUID boundTenantId = TenantContext.getCurrentTenant();
            if (boundTenantId != null && !Objects.equals(boundTenantId, parsed.tenantId())) {
                throw new UnauthorizedAccessException(
                        "Authenticated token tenant does not match the requested tenant context.");
            }

            String schema = parsed.schemaName();
            if (schema == null || schema.isBlank()) {
                schema = parsed.tenantId() == null ? TenantContext.PLATFORM_SCHEMA : tenantSchemaResolver.resolveTenantSchema(parsed.tenantId());
            }

            if (boundTenantId == null) {
                TenantContext.setCurrentTenant(parsed.tenantId());
                TenantContext.setCurrentSchema(schema);
            }

            final UserDetail principal = UserDetail.fromToken(parsed, schema);

            final var authentication = UsernamePasswordAuthenticationToken.authenticated(
                    principal, null, principal.getAuthorities());
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authentication);

            filterChain.doFilter(request, response);
        } catch (final RuntimeException ex) {
            SecurityContextHolder.clearContext();
            exceptionResolver.resolveException(request, response, null, ex);
        } finally {
            SecurityContextHolder.clearContext();
            TenantContext.restore(previousContext);
        }
    }

    private String resolveRequestPath(final HttpServletRequest request) {
        final String servletPath = request.getServletPath();
        return (servletPath != null && !servletPath.isBlank()) ? servletPath : request.getRequestURI();
    }
}
