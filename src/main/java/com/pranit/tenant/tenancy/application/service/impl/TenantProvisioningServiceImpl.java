package com.pranit.tenant.tenancy.application.service.impl;

import com.pranit.tenant.shared.api.event.TenantApprovedEvent;
import com.pranit.tenant.tenancy.application.service.TenantProvisioningService;
import com.pranit.tenant.tenancy.internal.domain.entity.Tenant;
import com.pranit.tenant.tenancy.internal.infrastructure.lock.ProvisioningLockManager;
import com.pranit.tenant.tenancy.internal.infrastructure.migration.TenantFlywayMigrator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Concrete PostgreSQL schema-per-tenant provisioning service extending
 * {@link TenantProvisioningTemplate} and executing asynchronously on virtual threads.
 */
@Slf4j
@Service
public class TenantProvisioningServiceImpl extends TenantProvisioningTemplate implements TenantProvisioningService {

    private final JdbcTemplate jdbcTemplate;
    private final TenantFlywayMigrator flywayMigrator;
    private final TenantProvisioningTransactionService transactionService;

    public TenantProvisioningServiceImpl(
            final JdbcTemplate jdbcTemplate,
            final TenantFlywayMigrator flywayMigrator,
            final TenantProvisioningTransactionService transactionService,
            final ApplicationEventPublisher eventPublisher,
            final ProvisioningLockManager lockManager
    ) {
        super(eventPublisher, lockManager);
        this.jdbcTemplate = jdbcTemplate;
        this.flywayMigrator = flywayMigrator;
        this.transactionService = transactionService;
    }

    @Override
    @Async("provisioningExecutor")
    public void provisionTenant(final UUID tenantId) {
        executeProvisioning(tenantId);
    }

    @Override
    protected Tenant loadTenant(final UUID tenantId) {
        return transactionService.loadActiveTenant(tenantId);
    }

    @Override
    protected void createSchema(final String schemaName) {
        jdbcTemplate.execute("CREATE SCHEMA IF NOT EXISTS " + schemaName);
    }

    @Override
    protected void runMigrations(final String schemaName) {
        flywayMigrator.migrateSchema(schemaName);
    }

    @Override
    protected void afterMigrationsHook(final Tenant tenant, final String schemaName) {
        publishEvent(TenantApprovedEvent.builder()
                .tenantId(tenant.getId())
                .companyCode(tenant.getCompanyCode())
                .schemaName(schemaName)
                .adminUsername(tenant.getAdminUsername())
                .adminEmail(tenant.getAdminEmail())
                .adminPassword(tenant.getAdminPassword())
                .build());
    }

    @Override
    protected void markApproved(final UUID tenantId, final String schemaName) {
        transactionService.markApprovedAndClearAdminPassword(tenantId, schemaName);
    }

    @Override
    protected void onProvisioningSucceeded(final Tenant tenant) {
        log.info("Tenant schema '{}' provisioned and approved for '{}'; awaiting platform admin activation.",
                tenant.getSchemaName(), tenant.getCompanyCode());
    }

    @Override
    protected void dropSchemaCascade(final String schemaName) {
        jdbcTemplate.execute("DROP SCHEMA IF EXISTS " + schemaName + " CASCADE");
    }

    @Override
    protected void resetStatusToPending(final UUID tenantId) {
        transactionService.resetStatusToPending(tenantId);
    }
}
