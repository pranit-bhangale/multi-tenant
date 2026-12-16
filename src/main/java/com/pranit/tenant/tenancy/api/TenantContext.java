package com.pranit.tenant.tenancy.api;

import com.pranit.tenant.shared.api.exception.TenantContextMissingException;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Thread-scoped holder for the active tenant identifier and PostgreSQL schema name.
 *
 * <p>Populated at request ingress by {@code TenantResolutionFilter} or around asynchronous
 * event/provisioning execution, and always cleared or restored in a {@code finally} block to
 * prevent cross-tenant context leakage across pooled threads.</p>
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
     * Captures the current thread's tenant context as an immutable {@link Snapshot}.
     *
     * @return snapshot of current tenant ID and schema name (fields may be {@code null})
     */
    public static Snapshot capture() {
        return new Snapshot(CURRENT_TENANT.get(), CURRENT_SCHEMA.get());
    }

    /**
     * Restores both tenant ID and schema bindings from a previously captured {@link Snapshot}.
     *
     * @param snapshot snapshot to restore (nullable, which clears the context)
     */
    public static void restore(final Snapshot snapshot) {
        if (snapshot == null) {
            clear();
        } else {
            setCurrentTenant(snapshot.tenantId());
            setCurrentSchema(snapshot.schemaName());
        }
    }

    /**
     * Wraps a {@link Runnable} so it executes with the calling thread's current {@link TenantContext}
     * and restores the worker thread's previous context in {@code finally}.
     *
     * @param action task to decorate
     * @return context-propagating {@link Runnable}
     */
    public static Runnable wrapWithCurrentContext(final Runnable action) {
        Objects.requireNonNull(action, "action must not be null");
        final Snapshot captured = capture();
        return () -> callWithTenant(captured.tenantId(), captured.schemaName(), () -> {
            action.run();
            return null;
        });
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
        final Snapshot previous = capture();
        try {
            setCurrentTenant(tenantId);
            setCurrentSchema(schemaName);
            return action.get();
        } finally {
            restore(previous);
        }
    }

    /**
     * Clears both tenant and schema bindings from the current thread.
     */
    public static void clear() {
        CURRENT_TENANT.remove();
        CURRENT_SCHEMA.remove();
    }

    /**
     * Immutable snapshot of {@link TenantContext} values captured for cross-thread propagation.
     *
     * @param tenantId   tenant UUID (nullable)
     * @param schemaName PostgreSQL schema name (nullable)
     */
    public record Snapshot(UUID tenantId, String schemaName) {

        public boolean isEmpty() {
            return tenantId == null && (schemaName == null || schemaName.isBlank());
        }
    }
}
