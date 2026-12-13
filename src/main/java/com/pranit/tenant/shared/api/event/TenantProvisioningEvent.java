package com.pranit.tenant.shared.api.event;

import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

/**
 * Sealed hierarchy of immutable lifecycle events emitted during tenant registration,
 * asynchronous schema provisioning, approval, and manual activation, streamed via SSE.
 */
public sealed interface TenantProvisioningEvent permits
        TenantProvisioningEvent.Pending,
        TenantProvisioningEvent.Started,
        TenantProvisioningEvent.SchemaCreated,
        TenantProvisioningEvent.MigrationsApplied,
        TenantProvisioningEvent.RolesSeeded,
        TenantProvisioningEvent.AdminMigrated,
        TenantProvisioningEvent.Completed,
        TenantProvisioningEvent.Activated,
        TenantProvisioningEvent.Failed {

    UUID tenantId();

    String schemaName();

    String stage();

    String message();

    Instant occurredAt();

    /**
     * Emitted when a tenant registers and awaits platform admin approval in {@code PENDING} state.
     */
    @Builder
    record Pending(
            UUID tenantId,
            String schemaName,
            String message,
            Instant occurredAt
    ) implements TenantProvisioningEvent {

        public Pending {
            if (occurredAt == null) occurredAt = Instant.now();
        }

        @Override
        public String stage() {
            return "PENDING";
        }
    }

    /**
     * Emitted when tenant provisioning starts on the async virtual-thread executor.
     */
    @Builder
    record Started(
            UUID tenantId,
            String schemaName,
            String message,
            Instant occurredAt
    ) implements TenantProvisioningEvent {

        public Started {
            if (occurredAt == null) occurredAt = Instant.now();
        }

        @Override
        public String stage() {
            return "PROVISIONING_STARTED";
        }
    }

    /**
     * Emitted once {@code CREATE SCHEMA IF NOT EXISTS} succeeds.
     */
    @Builder
    record SchemaCreated(
            UUID tenantId,
            String schemaName,
            String message,
            Instant occurredAt
    ) implements TenantProvisioningEvent {

        public SchemaCreated {
            if (occurredAt == null) occurredAt = Instant.now();
        }

        @Override
        public String stage() {
            return "SCHEMA_CREATED";
        }
    }

    /**
     * Emitted once tenant Flyway migrations complete.
     */
    @Builder
    record MigrationsApplied(
            UUID tenantId,
            String schemaName,
            String message,
            Instant occurredAt
    ) implements TenantProvisioningEvent {

        public MigrationsApplied {
            if (occurredAt == null) occurredAt = Instant.now();
        }

        @Override
        public String stage() {
            return "MIGRATIONS_APPLIED";
        }
    }

    /**
     * Emitted once constant roles and permissions are verified in the tenant schema.
     */
    @Builder
    record RolesSeeded(
            UUID tenantId,
            String schemaName,
            String message,
            Instant occurredAt
    ) implements TenantProvisioningEvent {

        public RolesSeeded {
            if (occurredAt == null) occurredAt = Instant.now();
        }

        @Override
        public String stage() {
            return "ROLES_SEEDED";
        }
    }

    /**
     * Emitted once the initial tenant administrator user is migrated into the tenant schema.
     */
    @Builder
    record AdminMigrated(
            UUID tenantId,
            String schemaName,
            String message,
            Instant occurredAt
    ) implements TenantProvisioningEvent {

        public AdminMigrated {
            if (occurredAt == null) occurredAt = Instant.now();
        }

        @Override
        public String stage() {
            return "ADMIN_MIGRATED";
        }
    }

    /**
     * Emitted once provisioning succeeds and the tenant reaches {@code APPROVED}
     * (awaiting manual platform admin activation before tenant resource access).
     */
    @Builder
    record Completed(
            UUID tenantId,
            String schemaName,
            String message,
            Instant occurredAt
    ) implements TenantProvisioningEvent {

        public Completed {
            if (occurredAt == null) occurredAt = Instant.now();
        }

        @Override
        public String stage() {
            return "APPROVED";
        }
    }

    /**
     * Terminal success event emitted when a platform admin manually activates the tenant ({@code ACTIVE}),
     * unlocking tenant login, registration, and workspace resource access.
     */
    @Builder
    record Activated(
            UUID tenantId,
            String schemaName,
            String message,
            Instant occurredAt
    ) implements TenantProvisioningEvent {

        public Activated {
            if (occurredAt == null) occurredAt = Instant.now();
        }

        @Override
        public String stage() {
            return "ACTIVE";
        }
    }

    /**
     * Terminal failure event indicating provisioning failed and was rolled back to {@code PENDING}.
     */
    @Builder
    record Failed(
            UUID tenantId,
            String schemaName,
            String message,
            String reason,
            Instant occurredAt
    ) implements TenantProvisioningEvent {

        public Failed {
            if (occurredAt == null) occurredAt = Instant.now();
        }

        @Override
        public String stage() {
            return "PROVISIONING_FAILED";
        }
    }
}
