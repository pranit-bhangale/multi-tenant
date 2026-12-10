package com.pranit.tenant.tenancy.internal.infrastructure.hibernate;

import com.pranit.tenant.tenancy.api.TenantContext;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;

/**
 * Resolves the active Hibernate tenant schema identifier from {@link TenantContext},
 * defaulting to {@link TenantContext#PLATFORM_SCHEMA} ({@code platform}).
 */
@Slf4j
public final class CurrentTenantIdentifierResolverImpl
        implements CurrentTenantIdentifierResolver<String> {

    @Override
    public String resolveCurrentTenantIdentifier() {
        final String schema = TenantContext.getCurrentSchema();
        final String resolved = (schema == null || schema.isBlank())
                ? TenantContext.PLATFORM_SCHEMA
                : schema;
        log.trace("Hibernate resolved tenant schema: {}", resolved);
        return resolved;
    }

    @Override
    public boolean validateExistingCurrentSessions() {
        return true;
    }
}
