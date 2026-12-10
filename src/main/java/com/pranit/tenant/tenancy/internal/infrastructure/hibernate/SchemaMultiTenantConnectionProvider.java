package com.pranit.tenant.tenancy.internal.infrastructure.hibernate;

import com.pranit.tenant.tenancy.api.SchemaNameValidator;
import com.pranit.tenant.tenancy.api.TenantContext;
import jakarta.persistence.PersistenceException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.engine.jdbc.connections.spi.MultiTenantConnectionProvider;
import org.jspecify.annotations.NonNull;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Hibernate {@link MultiTenantConnectionProvider} implementing PostgreSQL schema-per-tenant isolation.
 */
@Slf4j
@RequiredArgsConstructor
public final class SchemaMultiTenantConnectionProvider
        implements MultiTenantConnectionProvider<String> {

    private final DataSource dataSource;

    @Override
    public boolean isUnwrappableAs(final @NonNull Class<?> unwrapType) {
        return false;
    }

    @Override
    public <T> T unwrap(final @NonNull Class<T> unwrapType) {
        throw new PersistenceException("Cannot unwrap SchemaMultiTenantConnectionProvider to " + unwrapType);
    }

    @Override
    public Connection getAnyConnection() throws SQLException {
        return dataSource.getConnection();
    }

    @Override
    public void releaseAnyConnection(final Connection connection) throws SQLException {
        connection.close();
    }

    @Override
    public Connection getConnection(final String tenantIdentifier) throws SQLException {
        if (!SchemaNameValidator.INSTANCE.isValidSchemaOrPlatform(tenantIdentifier)) {
            throw new SQLException("Invalid tenant schema identifier: " + tenantIdentifier);
        }
        final Connection connection = getAnyConnection();
        try {
            try (Statement statement = connection.createStatement()) {
                if (TenantContext.PLATFORM_SCHEMA.equals(tenantIdentifier)) {
                    statement.execute("SET search_path TO " + TenantContext.PLATFORM_SCHEMA);
                } else {
                    statement.execute("SET search_path TO " + tenantIdentifier + ", " + TenantContext.PLATFORM_SCHEMA);
                }
            }
            log.trace("Hibernate connection bound to schema: {}", tenantIdentifier);
            return connection;
        } catch (final SQLException ex) {
            try {
                connection.close();
            } catch (final SQLException closeEx) {
                ex.addSuppressed(closeEx);
            }
            throw ex;
        }
    }

    @Override
    public void releaseConnection(final String tenantIdentifier, final Connection connection) {
        try (connection; Statement statement = connection.createStatement()) {
            statement.execute("SET search_path TO " + TenantContext.PLATFORM_SCHEMA);
        } catch (final SQLException ex) {
            log.error("Failed to reset search_path when releasing connection for schema {}", tenantIdentifier, ex);
        }
    }

    @Override
    public boolean supportsAggressiveRelease() {
        return false;
    }
}
