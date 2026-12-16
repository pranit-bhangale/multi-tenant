package com.pranit.tenant.tenancy.application.service.impl;

import com.pranit.tenant.shared.api.exception.TenantNotFoundException;
import com.pranit.tenant.shared.api.exception.TenantSchemaResolutionException;
import com.pranit.tenant.tenancy.api.TenantContext;
import com.pranit.tenant.tenancy.api.TenantSchemaResolver;
import com.pranit.tenant.tenancy.internal.domain.entity.TenantStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Resolves tenant identifiers and company codes directly against {@code platform.tenants}
 * using {@link JdbcTemplate}. Marks {@code active = true} strictly when status is {@code ACTIVE}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public final class TenantSchemaResolverImpl implements TenantSchemaResolver {

    private static final RowMapper<ResolvedTenant> RESOLVED_TENANT_MAPPER = (rs, _) -> {
        final UUID id = UUID.fromString(rs.getString("tenant_id"));
        final String code = rs.getString("company_code");
        final String schema = rs.getString("schema_name");
        final TenantStatus status = TenantStatus.valueOf(rs.getString("status"));
        final boolean active = status == TenantStatus.ACTIVE;
        return new ResolvedTenant(id, code, schema, status.name(), active);
    };

    private final JdbcTemplate jdbcTemplate;

    @Override
    public String resolveTenantSchema(final UUID tenantId) {
        if (tenantId == null) return TenantContext.PLATFORM_SCHEMA;
        return resolveByTenantId(tenantId).schemaName();
    }

    @Override
    public ResolvedTenant resolveByTenantId(final UUID tenantId) {
        if (tenantId == null) throw new TenantSchemaResolutionException("Tenant ID must not be null.");
        try {
            return jdbcTemplate.queryForObject("""
                    SELECT tenant_id, company_code, schema_name, status
                    FROM platform.tenants
                    WHERE tenant_id = ?
                      AND deleted = FALSE
                    """, RESOLVED_TENANT_MAPPER, tenantId);
        } catch (final EmptyResultDataAccessException ex) {
            throw new TenantNotFoundException("Tenant not found: " + tenantId);
        } catch (final Exception ex) {
            log.error("Failed to resolve tenant for tenantId={}", tenantId, ex);
            throw new TenantSchemaResolutionException("Unable to resolve tenant: " + tenantId, ex);
        }
    }

    @Override
    public ResolvedTenant resolveByCompanyCode(final String companyCode) {
        if (companyCode == null || companyCode.isBlank()) {
            throw new TenantSchemaResolutionException("Company code must not be blank.");
        }
        final String normalized = companyCode.trim().toLowerCase(Locale.ROOT);
        try {
            return jdbcTemplate.queryForObject("""
                    SELECT tenant_id, company_code, schema_name, status
                    FROM platform.tenants
                    WHERE company_code = ?
                      AND deleted = FALSE
                    """, RESOLVED_TENANT_MAPPER, normalized);
        } catch (final EmptyResultDataAccessException ex) {
            throw new TenantNotFoundException("Tenant not found for company code: " + normalized);
        } catch (final Exception ex) {
            log.error("Failed to resolve tenant for companyCode={}", normalized, ex);
            throw new TenantSchemaResolutionException("Unable to resolve tenant for company code: " + normalized, ex);
        }
    }

    @Override
    public List<ResolvedTenant> findAllProvisionedTenants() {
        return jdbcTemplate.query("""
                SELECT tenant_id, company_code, schema_name, status
                FROM platform.tenants
                WHERE deleted = FALSE
                  AND status IN ('APPROVED', 'ACTIVE', 'INACTIVE', 'SUSPENDED')
                """, RESOLVED_TENANT_MAPPER);
    }
}
