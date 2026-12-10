package com.pranit.tenant.tenancy.application.service.impl;

import com.pranit.tenant.notification.api.EmailPurpose;
import com.pranit.tenant.notification.api.EmailRouter;
import com.pranit.tenant.notification.api.TenantWelcomeEvent;
import com.pranit.tenant.shared.api.event.TenantApprovedEvent;
import com.pranit.tenant.shared.api.exception.TenantNotFoundException;
import com.pranit.tenant.shared.api.exception.TenantProvisioningException;
import com.pranit.tenant.tenancy.application.service.TenantProvisioningService;
import com.pranit.tenant.tenancy.internal.domain.entity.Tenant;
import com.pranit.tenant.tenancy.internal.domain.entity.TenantStatus;
import com.pranit.tenant.tenancy.internal.domain.repository.TenantRepository;
import org.flywaydb.core.Flyway;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.util.Map;
import java.util.UUID;

/**
 * Concrete PostgreSQL schema-per-tenant provisioning service extending
 * {@link AbstractTenantProvisioningTemplate} and executing asynchronously on virtual threads.
 */
@Service
public class TenantProvisioningServiceImpl
        extends AbstractTenantProvisioningTemplate
        implements TenantProvisioningService {

    private final JdbcTemplate jdbcTemplate;
    private final DataSource dataSource;
    private final TenantRepository tenantRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final EmailRouter emailRouter;

    public TenantProvisioningServiceImpl(
            final JdbcTemplate jdbcTemplate,
            final DataSource dataSource,
            final TenantRepository tenantRepository,
            final ApplicationEventPublisher eventPublisher,
            final EmailRouter emailRouter
    ) {
        super(eventPublisher);
        this.jdbcTemplate = jdbcTemplate;
        this.dataSource = dataSource;
        this.tenantRepository = tenantRepository;
        this.eventPublisher = eventPublisher;
        this.emailRouter = emailRouter;
    }

    @Override
    @Async("provisioningExecutor")
    public void provisionTenant(final UUID tenantId) {
        executeProvisioning(tenantId);
    }

    @Override
    protected Tenant loadTenant(final UUID tenantId) {
        return tenantRepository.findByIdAndDeletedFalse(tenantId)
                .orElseThrow(() -> new TenantNotFoundException("Tenant not found: " + tenantId));
    }

    @Override
    protected void createSchema(final String schemaName) {
        jdbcTemplate.execute("CREATE SCHEMA IF NOT EXISTS " + schemaName);
    }

    @Override
    protected void runMigrations(final String schemaName) {
        final Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .schemas(schemaName)
                .defaultSchema(schemaName)
                .locations("classpath:db/migration/tenant")
                .table("flyway_schema_history")
                .baselineOnMigrate(true)
                .validateOnMigrate(true)
                .cleanDisabled(true)
                .failOnMissingLocations(true)
                .load();
        flyway.migrate();
    }

    @Override
    protected void afterMigrationsHook(final Tenant tenant, final String schemaName) {
        eventPublisher.publishEvent(TenantApprovedEvent.builder()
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
        final int updated = tenantRepository.updateStatus(
                tenantId, TenantStatus.PROVISIONING, TenantStatus.APPROVED);
        if (updated != 1) {
            throw new TenantProvisioningException(
                    "Failed to transition tenant " + tenantId + " from PROVISIONING to APPROVED",
                    Map.of("tenantId", tenantId, "schemaName", schemaName),
                    null
            );
        }
    }

    @Override
    protected void onProvisioningSucceeded(final Tenant tenant) {
        emailRouter.send(
                TenantWelcomeEvent.builder()
                        .email(tenant.getAdminEmail())
                        .companyName(tenant.getCompanyName())
                        .companyCode(tenant.getCompanyCode())
                        .adminUsername(tenant.getAdminUsername())
                        .loginLink(emailRouter.buildLoginLink(tenant.getCompanyCode()))
                        .registrationLink(emailRouter.buildRegistrationLink(tenant.getCompanyCode()))
                        .build(),
                EmailPurpose.TENANT_WELCOME
        );
    }

    @Override
    protected void dropSchemaCascade(final String schemaName) {
        jdbcTemplate.execute("DROP SCHEMA IF EXISTS " + schemaName + " CASCADE");
    }

    @Override
    protected void resetStatusToPending(final UUID tenantId) {
        tenantRepository.updateStatus(tenantId, TenantStatus.PROVISIONING, TenantStatus.PENDING);
    }
}
