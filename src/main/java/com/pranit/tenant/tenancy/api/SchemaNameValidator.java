package com.pranit.tenant.tenancy.api;

import com.pranit.tenant.shared.api.exception.TenantSchemaResolutionException;

import java.util.regex.Pattern;

/**
 * Thread-safe {@code enum} Singleton validating PostgreSQL tenant schema identifiers
 * against a strict allowlist to prevent SQL injection in {@code search_path} and DDL.
 */
public enum SchemaNameValidator {

    INSTANCE;

    private static final Pattern VALID_TENANT_SCHEMA = Pattern.compile("^tenant_[a-z0-9_]{2,50}$");

    /**
     * Checks whether {@code schema} is either {@code platform} or a valid tenant schema name.
     */
    public boolean isValidSchemaOrPlatform(final String schema) {
        if (schema == null || schema.isBlank()) {
            return false;
        }
        return TenantContext.PLATFORM_SCHEMA.equals(schema)
                || VALID_TENANT_SCHEMA.matcher(schema).matches();
    }

    /**
     * Checks whether {@code schema} is a valid tenant schema ({@code tenant_<companyCode>}).
     */
    public boolean isValidTenantSchema(final String schema) {
        return schema != null && VALID_TENANT_SCHEMA.matcher(schema).matches();
    }

    /**
     * Asserts that {@code schema} is a valid tenant schema, throwing
     * {@link TenantSchemaResolutionException} otherwise.
     */
    public String requireValidTenantSchema(final String schema) {
        if (!isValidTenantSchema(schema)) {
            throw new TenantSchemaResolutionException("Rejected invalid tenant schema identifier: " + schema);
        }
        return schema;
    }
}
