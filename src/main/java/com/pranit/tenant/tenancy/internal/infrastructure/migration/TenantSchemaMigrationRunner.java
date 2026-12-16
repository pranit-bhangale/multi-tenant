package com.pranit.tenant.tenancy.internal.infrastructure.migration;

import com.pranit.tenant.tenancy.internal.domain.entity.Tenant;
import com.pranit.tenant.tenancy.internal.domain.entity.TenantStatus;
import com.pranit.tenant.tenancy.internal.domain.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Applies pending {@code classpath:db/migration/tenant} Flyway migrations to all existing
 * provisioned tenant schemas on application startup so schema upgrades never drift behind
 * new tenant provisioning.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TenantSchemaMigrationRunner implements ApplicationRunner {

    private static final Set<TenantStatus> PROVISIONED_STATUSES = EnumSet.of(
            TenantStatus.APPROVED,
            TenantStatus.ACTIVE,
            TenantStatus.INACTIVE,
            TenantStatus.SUSPENDED
    );

    private final TenantRepository tenantRepository;
    private final TenantFlywayMigrator flywayMigrator;

    @Override
    public void run(final @NonNull ApplicationArguments args) {
        final List<Tenant> provisionedTenants = tenantRepository.findAllByDeletedFalseAndStatusIn(PROVISIONED_STATUSES);
        if (provisionedTenants.isEmpty()) return;
        log.info("Running Flyway tenant schema verification/migrations across {} provisioned tenant(s).",
                provisionedTenants.size());
        for (final Tenant tenant : provisionedTenants) {
            flywayMigrator.migrateSchema(tenant.getSchemaName());
        }
    }
}
