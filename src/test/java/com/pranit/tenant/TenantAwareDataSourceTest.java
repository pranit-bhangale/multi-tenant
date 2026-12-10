package com.pranit.tenant;

import com.pranit.tenant.tenancy.api.TenantContext;
import com.pranit.tenant.tenancy.internal.infrastructure.datasource.TenantAwareDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests verifying {@link TenantAwareDataSource} sets PostgreSQL {@code search_path}
 * on connection acquisition and resets it back to {@code platform} on {@code close()}.
 */
class TenantAwareDataSourceTest {

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void setsTenantSearchPathAndResetsOnClose() throws Exception {
        final DataSource delegate = mock(DataSource.class);
        final Connection physical = mock(Connection.class);
        final Statement statement = mock(Statement.class);
        final List<String> executedSql = new ArrayList<>();

        when(delegate.getConnection()).thenReturn(physical);
        when(physical.createStatement()).thenReturn(statement);
        when(statement.execute(anyString())).thenAnswer(invocation -> {
            executedSql.add(invocation.getArgument(0));
            return false;
        });

        TenantContext.setCurrentTenant(UUID.randomUUID());
        TenantContext.setCurrentSchema("tenant_acme");

        final TenantAwareDataSource tenantDataSource = new TenantAwareDataSource(delegate);
        try (Connection conn = tenantDataSource.getConnection()) {
            assertThat(executedSql).containsExactly("SET search_path TO tenant_acme, platform");
        }

        assertThat(executedSql).containsExactly(
                "SET search_path TO tenant_acme, platform",
                "SET search_path TO platform"
        );
        verify(physical).close();
    }

    @Test
    void rejectsUnsafeSchemaIdentifier() throws Exception {
        final DataSource delegate = mock(DataSource.class);
        final Connection physical = mock(Connection.class);
        when(delegate.getConnection()).thenReturn(physical);

        TenantContext.setCurrentSchema("tenant_acme; DROP SCHEMA platform CASCADE");
        final TenantAwareDataSource tenantDataSource = new TenantAwareDataSource(delegate);

        assertThatThrownBy(tenantDataSource::getConnection)
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("Rejected invalid tenant schema identifier");
        verify(delegate, org.mockito.Mockito.never()).getConnection();
    }
}
