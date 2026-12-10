package com.pranit.tenant.tenancy.internal.infrastructure.isolation;

import org.hibernate.cfg.MultiTenancySettings;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.hibernate.engine.jdbc.connections.spi.MultiTenantConnectionProvider;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.boot.jooq.autoconfigure.DefaultConfigurationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;

/**
 * Wires Hibernate ORM and jOOQ isolation beans produced by {@link TenantIsolationFactory}.
 */
@Configuration
public class TenantIsolationConfiguration {

    @Bean
    public CurrentTenantIdentifierResolver<String> currentTenantIdentifierResolver(
            final TenantIsolationFactory isolationFactory
    ) {
        return isolationFactory.createIdentifierResolver();
    }

    @Bean
    public MultiTenantConnectionProvider<String> multiTenantConnectionProvider(
            final TenantIsolationFactory isolationFactory,
            final DataSource dataSource
    ) {
        return isolationFactory.createConnectionProvider(dataSource);
    }

    @Bean
    public HibernatePropertiesCustomizer multiTenantHibernateCustomizer(
            final CurrentTenantIdentifierResolver<String> identifierResolver,
            final MultiTenantConnectionProvider<String> connectionProvider
    ) {
        return hibernateProperties -> {
            hibernateProperties.put(MultiTenancySettings.MULTI_TENANT_IDENTIFIER_RESOLVER, identifierResolver);
            hibernateProperties.put(MultiTenancySettings.MULTI_TENANT_CONNECTION_PROVIDER, connectionProvider);
        };
    }

    @Bean
    public DefaultConfigurationCustomizer tenantJooqCustomizer(
            final TenantIsolationFactory isolationFactory,
            final DataSource dataSource
    ) {
        return isolationFactory.createJooqCustomizer(dataSource);
    }
}
