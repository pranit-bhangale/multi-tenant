package com.pranit.tenant.tenancy.api;

import com.pranit.tenant.shared.api.exception.TenantContextMissingException;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Thread-scoped holder for the active tenant identifier and PostgreSQL schema name.
 *
 * <p>Populated at request ingress by {@code TenantResolutionFilter} or around asynchronous
 * event/provisioning execution, and always cleared in a {@code finally} block to prevent
 * cross-tenant context leakage across pooled threads.</p>
 */
public final class TenantContext {

    public static final String PLATFORM_SCHEMA = "platform";

    private static final ThreadLocal<UUID> CURRENT_TENANT = new ThreadLocal<>();
    private static final ThreadLocal<String> CURRENT_SCHEMA = new ThreadLocal<>();

    private TenantContext() {
    }

    /**
     * @return current tenant {@link UUID}, or {@code null} when operating in platform context
     */
    public static UUID getCurrentTenant() {
        return CURRENT_TENANT.get();
    }

    /**
     * Binds the active tenant identifier to the current thread.
     *
     * @param tenantId active tenant identifier (nullable for platform-only operations)
     */
    public static void setCurrentTenant(final UUID tenantId) {
        if (tenantId == null) {
            CURRENT_TENANT.remove();
        } else {
            CURRENT_TENANT.set(tenantId);
        }
    }

    /**
     * @return current PostgreSQL schema name, or {@code null} if unset
     */
    public static String getCurrentSchema() {
        return CURRENT_SCHEMA.get();
    }

    /**
     * Binds the active PostgreSQL schema name to the current thread.
     *
     * @param schemaName validated schema name (e.g. {@code tenant_acme} or {@code platform})
     */
    public static void setCurrentSchema(final String schemaName) {
        if (schemaName == null || schemaName.isBlank()) {
            CURRENT_SCHEMA.remove();
        } else {
            CURRENT_SCHEMA.set(schemaName);
        }
    }

    /**
     * @return active tenant {@link UUID}
     * @throws TenantContextMissingException if no tenant is bound to the current thread
     */
    public static UUID requireCurrentTenant() {
        final UUID tenantId = CURRENT_TENANT.get();
        if (tenantId == null) {
            throw new TenantContextMissingException("Active tenant context is required for this operation.");
        }
        return tenantId;
    }

    /**
     * @return active tenant PostgreSQL schema name
     * @throws TenantContextMissingException if no tenant schema is bound (or only platform is set)
     */
    public static String requireCurrentTenantSchema() {
        final String schema = CURRENT_SCHEMA.get();
        if (schema == null || schema.isBlank() || PLATFORM_SCHEMA.equals(schema)) {
            throw new TenantContextMissingException(
                    "A provisioned tenant schema context is required (provide X-Tenant-Id or X-Company-Code header)."
            );
        }
        return schema;
    }

    /**
     * Executes a {@link Runnable} within the given tenant and schema context, restoring the
     * previous thread-local state upon completion.
     *
     * @param tenantId   tenant identifier
     * @param schemaName PostgreSQL schema name
     * @param action     task to run inside the tenant context
     */
    public static void runWithTenant(final UUID tenantId, final String schemaName, final Runnable action) {
        callWithTenant(tenantId, schemaName, () -> {
            action.run();
            return null;
        });
    }

    /**
     * Executes a {@link Supplier} within the given tenant and schema context, restoring the
     * previous thread-local state upon completion.
     *
     * @param tenantId   tenant identifier
     * @param schemaName PostgreSQL schema name
     * @param action     action to execute inside the tenant context
     * @param <T>        return type
     * @return result produced by {@code action}
     */
    public static <T> T callWithTenant(final UUID tenantId, final String schemaName, final Supplier<T> action) {
        Objects.requireNonNull(action, "action must not be null");
        final UUID previousTenant = CURRENT_TENANT.get();
        final String previousSchema = CURRENT_SCHEMA.get();
        try {
            setCurrentTenant(tenantId);
            setCurrentSchema(schemaName);
            return action.get();
        } finally {
            setCurrentTenant(previousTenant);
            setCurrentSchema(previousSchema);
        }
    }

    /**
     * Clears both tenant and schema bindings from the current thread.
     */
    public static void clear() {
        CURRENT_TENANT.remove();
        CURRENT_SCHEMA.remove();
    }
}
