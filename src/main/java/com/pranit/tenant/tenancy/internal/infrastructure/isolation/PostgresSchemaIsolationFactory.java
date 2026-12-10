package com.pranit.tenant.tenancy.internal.infrastructure.isolation;

import com.pranit.tenant.tenancy.internal.infrastructure.datasource.TenantAwareDataSource;
import com.pranit.tenant.tenancy.internal.infrastructure.hibernate.CurrentTenantIdentifierResolverImpl;
import com.pranit.tenant.tenancy.internal.infrastructure.hibernate.SchemaMultiTenantConnectionProvider;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.hibernate.engine.jdbc.connections.spi.MultiTenantConnectionProvider;
import org.jooq.impl.DataSourceConnectionProvider;
import org.springframework.boot.jooq.autoconfigure.DefaultConfigurationCustomizer;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;

/**
 * Concrete {@link TenantIsolationFactory} producing the PostgreSQL schema-per-tenant
 * ({@code SET search_path}) isolation family shared across Hibernate ORM and jOOQ.
 */
@Component
public final class PostgresSchemaIsolationFactory implements TenantIsolationFactory {

    @Override
    public DataSource createTenantAwareDataSource(final DataSource delegate) {
        return new TenantAwareDataSource(delegate);
    }

    @Override
    public CurrentTenantIdentifierResolver<String> createIdentifierResolver() {
        return new CurrentTenantIdentifierResolverImpl();
    }

    @Override
    public MultiTenantConnectionProvider<String> createConnectionProvider(final DataSource dataSource) {
        return new SchemaMultiTenantConnectionProvider(dataSource);
    }

    @Override
    public DefaultConfigurationCustomizer createJooqCustomizer(final DataSource dataSource) {
        final DataSource tenantAware = createTenantAwareDataSource(dataSource);
        return configuration -> {
            configuration.setConnectionProvider(new DataSourceConnectionProvider(tenantAware));
            configuration.settings().withRenderSchema(false);
        };
    }
}
