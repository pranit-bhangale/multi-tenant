package com.pranit.tenant.tenancy.internal.infrastructure.isolation;

import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.hibernate.engine.jdbc.connections.spi.MultiTenantConnectionProvider;
import org.springframework.boot.jooq.autoconfigure.DefaultConfigurationCustomizer;

import javax.sql.DataSource;

/**
 * Abstract Factory producing a coordinated family of multi-tenant persistence isolation
 * collaborators spanning JDBC/jOOQ {@link DataSource} wrapping, Hibernate ORM tenant
 * identification, Hibernate connection routing, and jOOQ SQL rendering customization.
 */
public interface TenantIsolationFactory {

    DataSource createTenantAwareDataSource(DataSource delegate);

    CurrentTenantIdentifierResolver<String> createIdentifierResolver();

    MultiTenantConnectionProvider<String> createConnectionProvider(DataSource dataSource);

    DefaultConfigurationCustomizer createJooqCustomizer(DataSource dataSource);
}
