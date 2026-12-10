package com.pranit.tenant.tenancy.internal.infrastructure.web;

import com.pranit.tenant.shared.api.exception.InvalidDomainRequestException;
import com.pranit.tenant.shared.api.exception.InvalidTenantStateException;
import com.pranit.tenant.tenancy.api.TenantContext;
import com.pranit.tenant.tenancy.api.TenantSchemaResolver;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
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
 * <p>Delegates any domain/resolution failures to Spring MVC's {@link HandlerExceptionResolver}
 * so errors produce RFC 9457 {@code ProblemDetail} responses consistently.</p>
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public final class TenantResolutionFilter extends OncePerRequestFilter {

    public static final String HEADER_TENANT_ID = "X-Tenant-Id";
    public static final String HEADER_COMPANY_CODE = "X-Company-Code";

    private static final List<String> PLATFORM_ENDPOINTS = List.of(
            "/api/v1/auth/**",
            "/api/v1/tenants/**",
            "/swagger-ui/**",
            "/v3/api-docs/**",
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
        final String uri = request.getRequestURI();
        // /api/v1/tenants/me still benefits from header resolution if supplied
        if ("/api/v1/tenants/me".equals(uri)) {
            return false;
        }
        return PLATFORM_ENDPOINTS.stream().anyMatch(pattern -> pathMatcher.match(pattern, uri));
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

            if (rawTenantId != null && !rawTenantId.isBlank()) {
                final UUID tenantId = parseTenantId(rawTenantId);
                final var resolved = tenantSchemaResolver.resolveByTenantId(tenantId);
                if (!resolved.active()) {
                    throw new InvalidTenantStateException(
                            "Tenant '" + resolved.companyCode() + "' is not active (current status: "
                                    + resolved.status() + ").");
                }
                TenantContext.setCurrentTenant(resolved.tenantId());
                TenantContext.setCurrentSchema(resolved.schemaName());
                log.debug("Resolved tenant context via {}: tenantId={}, schema={}",
                        HEADER_TENANT_ID, resolved.tenantId(), resolved.schemaName());
            } else if (rawCompanyCode != null && !rawCompanyCode.isBlank()) {
                final var resolved = tenantSchemaResolver.resolveByCompanyCode(rawCompanyCode);
                if (!resolved.active()) {
                    throw new InvalidTenantStateException(
                            "Tenant '" + resolved.companyCode() + "' is not active (current status: "
                                    + resolved.status() + ").");
                }
                TenantContext.setCurrentTenant(resolved.tenantId());
                TenantContext.setCurrentSchema(resolved.schemaName());
                log.debug("Resolved tenant context via {}: tenantId={}, schema={}",
                        HEADER_COMPANY_CODE, resolved.tenantId(), resolved.schemaName());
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

    private UUID parseTenantId(final String rawTenantId) {
        try {
            return UUID.fromString(rawTenantId.trim());
        } catch (final IllegalArgumentException ex) {
            throw new InvalidDomainRequestException("Invalid UUID in " + HEADER_TENANT_ID + " header.");
        }
    }
}
