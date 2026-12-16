package com.pranit.tenant.tenancy.internal.infrastructure.web;

import com.pranit.tenant.shared.api.exception.InvalidDomainRequestException;
import com.pranit.tenant.shared.api.exception.InvalidTenantStateException;
import com.pranit.tenant.tenancy.api.TenantContext;
import com.pranit.tenant.tenancy.api.TenantSchemaResolver;
import com.pranit.tenant.tenancy.api.TenantSchemaResolver.ResolvedTenant;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

/**
 * Servlet filter that initializes {@link TenantContext} per HTTP request from {@code X-Tenant-Id}
 * or {@code X-Company-Code} headers and deterministically clears it in {@code finally}.
 *
 * <p>Registered inside Spring Security's {@code SecurityFilterChain} (after {@code CorsFilter}
 * and before {@code JwtAuthenticationFilter}) so CORS headers apply to tenant-resolution errors
 * and header-bound tenant context is available for JWT cross-tenant verification.</p>
 */
@Slf4j
@Component("tenantResolutionFilter")
public final class TenantResolutionFilter extends OncePerRequestFilter {

    public static final String HEADER_TENANT_ID = "X-Tenant-Id";
    public static final String HEADER_COMPANY_CODE = "X-Company-Code";

    private static final List<String> PLATFORM_ENDPOINTS = List.of(
            "/api/auth/**", "/api/tenants/**",
            "/swagger-ui/**", "/v3/api-docs/**",
            "/actuator/**"
    );

    private final TenantSchemaResolver tenantSchemaResolver;
    private final HandlerExceptionResolver exceptionResolver;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    public TenantResolutionFilter(
            final TenantSchemaResolver tenantSchemaResolver,
            @Qualifier("handlerExceptionResolver") final HandlerExceptionResolver exceptionResolver
    ) {
        this.tenantSchemaResolver = tenantSchemaResolver;
        this.exceptionResolver = exceptionResolver;
    }

    @Override
    protected boolean shouldNotFilter(final @NonNull HttpServletRequest request) {
        if (HttpMethod.OPTIONS.matches(request.getMethod())) return true;
        final String path = resolveRequestPath(request);
        if ("/api/tenants/me".equals(path)) return false;
        return PLATFORM_ENDPOINTS.stream().anyMatch(pattern -> pathMatcher.match(pattern, path));
    }

    @Override
    protected void doFilterInternal(
            final @NonNull HttpServletRequest request,
            final @NonNull HttpServletResponse response,
            final @NonNull FilterChain filterChain
    ) throws ServletException, IOException {
        try {
            final String rawTenantId = request.getHeader(HEADER_TENANT_ID);
            final String rawCompanyCode = request.getHeader(HEADER_COMPANY_CODE);
            final boolean hasTenantId = rawTenantId != null && !rawTenantId.isBlank();
            final boolean hasCompanyCode = rawCompanyCode != null && !rawCompanyCode.isBlank();
            if (hasTenantId || hasCompanyCode) {
                final ResolvedTenant resolved = resolveAndValidateConsistentTenant(
                        hasTenantId ? rawTenantId : null,
                        hasCompanyCode ? rawCompanyCode : null
                );
                TenantContext.setCurrentTenant(resolved.tenantId());
                TenantContext.setCurrentSchema(resolved.schemaName());
                log.debug("Resolved tenant context: tenantId={}, schema={}",
                        resolved.tenantId(), resolved.schemaName());
            } else {
                TenantContext.setCurrentSchema(TenantContext.PLATFORM_SCHEMA);
            }

            filterChain.doFilter(request, response);
        } catch (final RuntimeException ex) {
            TenantContext.clear();
            exceptionResolver.resolveException(request, response, null, ex);
        } finally {
            TenantContext.clear();
        }
    }

    private ResolvedTenant resolveAndValidateConsistentTenant(
            final String rawTenantId, final String rawCompanyCode
    ) {
        final ResolvedTenant byId = rawTenantId != null
                ? requireActive(tenantSchemaResolver.resolveByTenantId(parseTenantId(rawTenantId))) : null;
        final ResolvedTenant byCode = rawCompanyCode != null
                ? requireActive(tenantSchemaResolver.resolveByCompanyCode(rawCompanyCode)) : null;

        if (byId != null && byCode != null && !byId.tenantId().equals(byCode.tenantId())) {
            throw new InvalidDomainRequestException(
                    "Conflicting " + HEADER_TENANT_ID + " and " + HEADER_COMPANY_CODE + " headers.");
        }
        return byId != null ? byId : byCode;
    }

    private ResolvedTenant requireActive(final ResolvedTenant resolved) {
        if (!resolved.active()) {
            throw new InvalidTenantStateException(
                    "Tenant '" + resolved.companyCode() + "' is not active (current status: "
                            + resolved.status() + ").");
        }
        return resolved;
    }

    private UUID parseTenantId(final String rawTenantId) {
        try {
            return UUID.fromString(rawTenantId.trim());
        } catch (final IllegalArgumentException ex) {
            throw new InvalidDomainRequestException("Invalid UUID in " + HEADER_TENANT_ID + " header.");
        }
    }

    private String resolveRequestPath(final HttpServletRequest request) {
        final String servletPath = request.getServletPath();
        return (servletPath != null && !servletPath.isBlank()) ? servletPath : request.getRequestURI();
    }

    /**
     * Prevents Spring Boot from registering {@link TenantResolutionFilter} as a standalone outer
     * Servlet filter outside Spring Security's {@code SecurityFilterChain}.
     */
    @Configuration
    static class TenantResolutionFilterRegistration {

        @Bean
        FilterRegistrationBean<TenantResolutionFilter> disableTenantFilterAutoRegistration(final TenantResolutionFilter filter) {
            final FilterRegistrationBean<TenantResolutionFilter> registration = new FilterRegistrationBean<>(filter);
            registration.setEnabled(false);
            return registration;
        }
    }
}
