package com.pranit.tenant.tenancy.internal.infrastructure.migration;

import com.pranit.tenant.tenancy.api.SchemaNameValidator;
import lombok.RequiredArgsConstructor;
import org.flywaydb.core.Flyway;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;

/**
 * Shared Flyway migrator applying {@code classpath:db/migration/tenant} scripts to an
 * isolated, allowlist-validated PostgreSQL tenant schema.
 */
@Component
@RequiredArgsConstructor
public class TenantFlywayMigrator {

    private final DataSource dataSource;

    /**
     * Runs pending tenant Flyway migrations inside {@code schemaName}.
     *
     * @param schemaName validated tenant schema name
     */
    public void migrateSchema(final String schemaName) {
        final String validated = SchemaNameValidator.INSTANCE.requireValidTenantSchema(schemaName);
        Flyway.configure()
                .dataSource(dataSource)
                .schemas(validated)
                .defaultSchema(validated)
                .locations("classpath:db/migration/tenant")
                .table("flyway_schema_history")
                .baselineOnMigrate(true)
                .validateOnMigrate(true)
                .cleanDisabled(true)
                .failOnMissingLocations(true)
                .load()
                .migrate();
    }
}
