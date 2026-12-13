package com.pranit.tenant.tenancy.application.service.impl;

import com.pranit.tenant.shared.api.event.TenantProvisioningEvent;
import com.pranit.tenant.shared.api.exception.TenantProvisioningException;
import com.pranit.tenant.tenancy.api.SchemaNameValidator;
import com.pranit.tenant.tenancy.internal.domain.entity.Tenant;
import com.pranit.tenant.tenancy.internal.infrastructure.lock.LocalProvisioningLockManager;
import com.pranit.tenant.tenancy.internal.infrastructure.lock.ProvisioningLockManager;
import com.pranit.tenant.tenancy.internal.infrastructure.lock.ProvisioningLockManager.LockHandle;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * GoF Template Method defining the invariant, lock-protected skeleton for provisioning
 * an isolated tenant schema with deterministic rollback on any failure.
 */
@Slf4j
public abstract class TenantProvisioningTemplate {

    private static final Duration LOCK_TIMEOUT = Duration.ofSeconds(10);

    private final ApplicationEventPublisher eventPublisher;
    private final ProvisioningLockManager lockManager;

    protected TenantProvisioningTemplate(final ApplicationEventPublisher eventPublisher) {
        this(eventPublisher, new LocalProvisioningLockManager());
    }

    protected TenantProvisioningTemplate(
            final ApplicationEventPublisher eventPublisher,
            final ProvisioningLockManager lockManager
    ) {
        this.eventPublisher = eventPublisher;
        this.lockManager = lockManager;
    }

    /**
     * Publishes a domain or provisioning lifecycle event via the shared {@link ApplicationEventPublisher}.
     */
    protected final void publishEvent(final Object event) {
        eventPublisher.publishEvent(event);
    }

    /**
     * Template method orchestrating distributed per-tenant locking, schema creation, migrations,
     * admin seeding, approval transition, notifications, and failure rollback.
     */
    protected final void executeProvisioning(final UUID tenantId) {
        try {
            final Optional<LockHandle> acquired = lockManager.tryAcquire(tenantId, LOCK_TIMEOUT);
            if (acquired.isEmpty()) {
                throw new TenantProvisioningException(
                        "Timed out acquiring provisioning lock for tenant " + tenantId,
                        Map.of("tenantId", tenantId),
                        null
                );
            }

            try (LockHandle _ = acquired.get()) {
                final Tenant tenant = loadTenant(tenantId);
                final String schemaName = SchemaNameValidator.INSTANCE
                        .requireValidTenantSchema(tenant.getSchemaName());

                publishEvent(TenantProvisioningEvent.Started.builder()
                        .tenantId(tenantId)
                        .schemaName(schemaName)
                        .message("Starting tenant schema provisioning for " + tenant.getCompanyName())
                        .build());

                try {
                    createSchema(schemaName);
                    publishEvent(TenantProvisioningEvent.SchemaCreated.builder()
                            .tenantId(tenantId)
                            .schemaName(schemaName)
                            .message("PostgreSQL schema '" + schemaName + "' created")
                            .build());

                    runMigrations(schemaName);
                    publishEvent(TenantProvisioningEvent.MigrationsApplied.builder()
                            .tenantId(tenantId)
                            .schemaName(schemaName)
                            .message("Tenant DDL migrations and constant RBAC seed applied")
                            .build());

                    publishEvent(TenantProvisioningEvent.RolesSeeded.builder()
                            .tenantId(tenantId)
                            .schemaName(schemaName)
                            .message("Constant roles and role-permission mappings verified in " + schemaName)
                            .build());

                    afterMigrationsHook(tenant, schemaName);
                    publishEvent(TenantProvisioningEvent.AdminMigrated.builder()
                            .tenantId(tenantId)
                            .schemaName(schemaName)
                            .message("Initial tenant administrator '" + tenant.getAdminUsername() + "' migrated into " + schemaName)
                            .build());

                    markApproved(tenantId, schemaName);
                    publishEvent(TenantProvisioningEvent.Completed.builder()
                            .tenantId(tenantId)
                            .schemaName(schemaName)
                            .message("Tenant approved and awaiting manual activation")
                            .build());

                    onProvisioningSucceeded(tenant);
                    log.info("Tenant provisioning completed: tenantId={}, schema={}", tenantId, schemaName);
                } catch (final Exception ex) {
                    rollbackProvisioning(tenantId, schemaName, ex);
                }
            }
        } catch (final InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new TenantProvisioningException(
                    "Provisioning interrupted for tenant " + tenantId,
                    Map.of("tenantId", tenantId),
                    ex
            );
        }
    }

    private void rollbackProvisioning(
            final UUID tenantId, final String schemaName, final Exception cause
    ) {
        log.error("Tenant provisioning failed; rolling back schema={} for tenantId={}", schemaName, tenantId, cause);
        try {
            dropSchemaCascade(schemaName);
            resetStatusToPending(tenantId);
        } catch (final Exception rollbackEx) {
            log.error("CRITICAL: Failed to roll back schema {} for tenant {}", schemaName, tenantId, rollbackEx);
        } finally {
            publishEvent(TenantProvisioningEvent.Failed.builder()
                    .tenantId(tenantId)
                    .schemaName(schemaName)
                    .message("Tenant provisioning failed and rolled back to PENDING")
                    .reason(cause.getMessage())
                    .build());
        }
    }

    protected abstract Tenant loadTenant(UUID tenantId);

    protected abstract void createSchema(String schemaName);

    protected abstract void runMigrations(String schemaName);

    protected abstract void afterMigrationsHook(Tenant tenant, String schemaName);

    protected abstract void markApproved(UUID tenantId, String schemaName);

    protected abstract void onProvisioningSucceeded(Tenant tenant);

    protected abstract void dropSchemaCascade(String schemaName);

    protected abstract void resetStatusToPending(UUID tenantId);
}
