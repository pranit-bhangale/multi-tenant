package com.pranit.tenant.tenancy.internal.infrastructure.datasource;

import com.pranit.tenant.tenancy.api.SchemaNameValidator;
import com.pranit.tenant.tenancy.api.TenantContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.datasource.AbstractDataSource;

import javax.sql.DataSource;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Objects;

/**
 * Tenant-aware {@link DataSource} decorator used by jOOQ and raw JDBC clients.
 *
 * <p>Validates schema names via {@link SchemaNameValidator#INSTANCE} prior to borrowing
 * a pooled connection, sets PostgreSQL {@code search_path} to {@code <tenant_schema>, platform},
 * and resets {@code search_path} back to {@code platform} via a {@link Connection} proxy on {@code close()}.</p>
 */
@Slf4j
public final class TenantAwareDataSource extends AbstractDataSource {

    private static final String PLATFORM_SCHEMA = TenantContext.PLATFORM_SCHEMA;

    private final DataSource delegate;

    public TenantAwareDataSource(final DataSource delegate) {
        this.delegate = Objects.requireNonNull(delegate, "delegate DataSource must not be null");
    }

    @Override
    public Connection getConnection() throws SQLException {
        final String schema = resolveValidatedSchema();
        final Connection physical = delegate.getConnection();
        return prepareConnection(physical, schema);
    }

    @Override
    public Connection getConnection(final String username, final String password) throws SQLException {
        final String schema = resolveValidatedSchema();
        final Connection physical = delegate.getConnection(username, password);
        return prepareConnection(physical, schema);
    }

    private Connection prepareConnection(final Connection physical, final String schema) throws SQLException {
        try {
            applySearchPath(physical, schema);
            return wrapWithResetOnClose(physical);
        } catch (final SQLException ex) {
            physical.close();
            throw ex;
        }
    }

    private String resolveValidatedSchema() throws SQLException {
        final String schema = TenantContext.getCurrentSchema();
        if (schema == null || schema.isBlank() || PLATFORM_SCHEMA.equals(schema)) return PLATFORM_SCHEMA;
        if (!SchemaNameValidator.INSTANCE.isValidTenantSchema(schema)) {
            throw new SQLException("Rejected invalid tenant schema identifier: " + schema);
        }
        return schema;
    }

    private void applySearchPath(final Connection connection, final String schema) throws SQLException {
        final String searchPathSql = PLATFORM_SCHEMA.equals(schema)
                ? "SET search_path TO " + PLATFORM_SCHEMA : "SET search_path TO " + schema + ", " + PLATFORM_SCHEMA;
        try (Statement stmt = connection.createStatement()) {
            stmt.execute(searchPathSql);
        }
        log.trace("Applied jOOQ/JDBC search_path: {}", searchPathSql);
    }

    private Connection wrapWithResetOnClose(final Connection physical) {
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (_, method, args) -> {
                    if ("close".equals(method.getName()) && (args == null || args.length == 0)) {
                        try (Statement stmt = physical.createStatement()) {
                            stmt.execute("SET search_path TO " + PLATFORM_SCHEMA);
                        } catch (final SQLException ex) {
                            log.warn("Failed to reset search_path before returning connection to pool", ex);
                        }
                        physical.close();
                        return null;
                    }
                    try {
                        return method.invoke(physical, args);
                    } catch (final InvocationTargetException ex) {
                        throw ex.getTargetException();
                    }
                }
        );
    }
}
