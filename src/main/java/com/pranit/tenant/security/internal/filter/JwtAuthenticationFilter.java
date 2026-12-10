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

/**
 * Validates RS256 access tokens, verifies Redis revocation status, initializes
 * {@link TenantContext} if not already resolved via request headers, and binds
 * {@link UserDetail} as the Spring Security authentication principal.
 */
@Slf4j
@Component
public final class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final List<String> PUBLIC_PATHS = List.of(
            "/api/v1/auth/login",
            "/api/v1/auth/register",
            "/api/v1/auth/refresh",
            "/api/v1/tenants/register",
            "/swagger-ui/**",
            "/v3/api-docs/**",
            "/actuator/**"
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
        final String uri = request.getRequestURI();
        return PUBLIC_PATHS.stream().anyMatch(pattern -> pathMatcher.match(pattern, uri));
    }

    @Override
    protected void doFilterInternal(
            final @NonNull HttpServletRequest request,
            final @NonNull HttpServletResponse response,
            final @NonNull FilterChain filterChain
    ) throws ServletException, IOException {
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

            String schema = parsed.schemaName();
            if (schema == null || schema.isBlank()) {
                schema = parsed.tenantId() == null
                        ? TenantContext.PLATFORM_SCHEMA
                        : tenantSchemaResolver.resolveTenantSchema(parsed.tenantId());
            }

            if (TenantContext.getCurrentTenant() == null) {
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
        }
    }
}
